import { useEffect, useRef, useSyncExternalStore } from 'react';
import { QueryClient, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useI18n } from '@/i18n';
import { TranslationKey } from '@/i18n/translations';
import { API_BASE_URL, refreshAccessToken } from '../../shared/api/apiClient';
import { authToken } from '../../shared/api/authToken';
import { useCurrentUser } from '../../shared/hooks/useCurrentUser';
import { BookingResponse, PageResponse, UserResponse } from '../../shared/types/domain';

/** Polling dự phòng khi SSE không khả dụng (SSE là kênh chính). */
export const BOOKINGS_REFETCH_INTERVAL = 60_000;

const SSE_PATH = '/bookings/stream';
const CHANGE_DEBOUNCE_MS = 300;
const OWN_CHANGE_TTL_MS = 5_000;
const MAX_RECONNECT_DELAY_MS = 30_000;
const LIVE_TOAST_ID = 'booking-live-status';

type LiveStatus = 'disconnected' | 'connecting' | 'connected';

let liveStatus: LiveStatus = 'disconnected';
const liveStatusListeners = new Set<() => void>();

function setLiveStatus(next: LiveStatus) {
  if (liveStatus === next) {
    return;
  }
  liveStatus = next;
  liveStatusListeners.forEach((listener) => listener());
}

function subscribeLiveStatus(listener: () => void) {
  liveStatusListeners.add(listener);
  return () => {
    liveStatusListeners.delete(listener);
  };
}

export function useBookingLiveStatus(): LiveStatus {
  return useSyncExternalStore(subscribeLiveStatus, () => liveStatus);
}

/** Collects visible bookings from every cached paginated booking list. */
function getCachedBookings(queryClient: QueryClient) {
  const byId = new Map<number, BookingResponse>();
  const entries = queryClient.getQueriesData<BookingResponse | PageResponse<BookingResponse>>({
    queryKey: ['bookings'],
  });
  for (const [, data] of entries) {
    if (data && 'content' in data && Array.isArray(data.content)) {
      for (const booking of data.content) {
        byId.set(booking.id, booking);
      }
    }
  }
  return Array.from(byId.values());
}

// Các booking do chính tab này vừa mutate: SSE event vẫn tới nhưng không cần toast.
const ownChanges = new Map<number, number>();

export function markOwnBookingChange(id: number) {
  const now = Date.now();
  ownChanges.set(id, now);
  for (const [key, timestamp] of ownChanges) {
    if (now - timestamp > OWN_CHANGE_TTL_MS) {
      ownChanges.delete(key);
    }
  }
}

function isOwnChange(id: number) {
  const timestamp = ownChanges.get(id);
  if (timestamp === undefined) {
    return false;
  }
  if (Date.now() - timestamp > OWN_CHANGE_TTL_MS) {
    ownChanges.delete(id);
    return false;
  }
  return true;
}

interface BookingChangedEvent {
  table: string;
  op: 'INSERT' | 'UPDATE' | 'DELETE';
  id: number;
}

interface BookingToast {
  level: 'info' | 'success' | 'warning';
  messageKey: TranslationKey;
  params: Record<string, string | number>;
  toastId: string;
}

/**
 * Quyết định có toast hay không dựa trên thay đổi cũ → mới và vai trò người xem.
 * Trả về null nghĩa là chỉ refetch im lặng (mặc định cho mọi thay đổi không liên quan).
 */
function describeBookingChange(
  prev: BookingResponse | undefined,
  next: BookingResponse | undefined,
  user: UserResponse | undefined,
): BookingToast | null {
  if (!user || !next || isOwnChange(next.id)) {
    return null;
  }

  const id = next.id;
  const statusChanged = prev !== undefined && prev.status !== next.status;

  if (user.role === 'CUSTOMER') {
    if (next.customer.id !== user.id || !prev || !statusChanged) {
      return null;
    }
    if (next.status === 'ASSIGNED') {
      return {
        level: 'info',
        messageKey: 'bookings.notify.assigned',
        params: { id, staff: next.assignedStaff?.fullName ?? '' },
        toastId: `booking-${id}-assigned`,
      };
    }
    if (next.status === 'COMPLETED') {
      return {
        level: 'success',
        messageKey: 'bookings.notify.completed',
        params: { id },
        toastId: `booking-${id}-completed`,
      };
    }
    if (next.status === 'CANCELLED') {
      return {
        level: 'warning',
        messageKey: 'bookings.notify.cancelled',
        params: { id },
        toastId: `booking-${id}-cancelled`,
      };
    }
    return null;
  }

  if (user.role === 'STAFF') {
    const wasMine = prev?.assignedStaff?.id === user.id;
    const isMine = next.assignedStaff?.id === user.id;
    if (isMine && !wasMine) {
      return {
        level: 'info',
        messageKey: 'bookings.notify.newAssignment',
        params: { id, pet: next.pet.name },
        toastId: `booking-${id}-assigned-to-me`,
      };
    }
    if (wasMine && statusChanged && next.status === 'CANCELLED') {
      return {
        level: 'warning',
        messageKey: 'bookings.notify.customerCancelled',
        params: { id },
        toastId: `booking-${id}-staff-cancelled`,
      };
    }
    return null;
  }

  // ADMIN: cập nhật danh sách im lặng, không toast từng thay đổi.
  return null;
}

function parseSseFrame(raw: string): { event: string; data: string } | null {
  let event = 'message';
  const dataLines: string[] = [];
  for (const line of raw.split('\n')) {
    if (line.startsWith(':')) {
      continue; // heartbeat comment
    }
    if (line.startsWith('event:')) {
      event = line.slice(6).trim();
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).trimStart());
    }
  }
  if (dataLines.length === 0) {
    return null;
  }
  return { event, data: dataLines.join('\n') };
}

function sleep(ms: number, signal: AbortSignal) {
  return new Promise<void>((resolve) => {
    const done = () => {
      window.clearTimeout(timer);
      signal.removeEventListener('abort', done);
      resolve();
    };
    const timer = window.setTimeout(done, ms);
    signal.addEventListener('abort', done, { once: true });
  });
}

async function openBookingStream(
  token: string,
  signal: AbortSignal,
  onOpen: () => void,
  onChange: (id: number) => void,
): Promise<'unauthorized' | 'ended'> {
  const response = await fetch(`${API_BASE_URL}${SSE_PATH}`, {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'text/event-stream',
    },
    signal,
  });
  if (response.status === 401) {
    return 'unauthorized';
  }
  if (!response.ok || !response.body) {
    throw new Error(`SSE request failed with status ${response.status}`);
  }

  onOpen();

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) {
        break;
      }
      buffer += decoder.decode(value, { stream: true });
      let boundary = buffer.indexOf('\n\n');
      while (boundary !== -1) {
        const raw = buffer.slice(0, boundary);
        buffer = buffer.slice(boundary + 2);
        boundary = buffer.indexOf('\n\n');

        const frame = parseSseFrame(raw);
        if (frame?.event !== 'booking-changed') {
          continue;
        }
        try {
          const payload = JSON.parse(frame.data) as BookingChangedEvent;
          if (typeof payload.id === 'number') {
            onChange(payload.id);
          }
        } catch {
          // bỏ qua frame lỗi định dạng
        }
      }
    }
  } finally {
    reader.releaseLock();
  }
  return 'ended';
}

/**
 * Mở kết nối SSE tới /api/bookings/stream (dùng fetch để gửi được Bearer token),
 * gộp event trong 300ms, refetch danh sách và toast cho các thay đổi liên quan tới user hiện tại.
 */
export function useBookingEvents() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const { t } = useI18n();
  const { data: user } = useCurrentUser();

  const tRef = useRef(t);
  tRef.current = t;
  const userRef = useRef(user);
  userRef.current = user;
  const navigateRef = useRef(navigate);
  navigateRef.current = navigate;

  const pendingIdsRef = useRef(new Set<number>());
  const flushTimerRef = useRef<number | null>(null);

  const userId = user?.id;
  const userRole = user?.role;

  useEffect(() => {
    if (!userId || !userRole) {
      return;
    }

    const abort = new AbortController();
    const pendingIds = pendingIdsRef.current;
    let reconnectAttempt = 0;
    let connectedOnce = false;
    let disconnectToastShown = false;

    const processChanges = async (ids: number[]) => {
      const prevList = getCachedBookings(queryClient);
      const prevById = new Map(prevList.map((booking) => [booking.id, booking]));
      const prevDetails = new Map<number, BookingResponse>();
      for (const id of ids) {
        const detail = queryClient.getQueryData<BookingResponse>(['booking', id]);
        if (detail) {
          prevDetails.set(id, detail);
        }
      }

      await queryClient.invalidateQueries({ queryKey: ['bookings'] });
      await queryClient.invalidateQueries({ queryKey: ['notifications'] });
      await Promise.all(ids.map((id) => queryClient.invalidateQueries({ queryKey: ['booking', id] })));

      if (document.hidden) {
        return;
      }

      const nextList = getCachedBookings(queryClient);
      const nextById = new Map(nextList.map((booking) => [booking.id, booking]));
      for (const id of ids) {
        const prev = prevById.get(id) ?? prevDetails.get(id);
        const next = nextById.get(id) ?? queryClient.getQueryData<BookingResponse>(['booking', id]);
        const spec = describeBookingChange(prev, next, userRef.current);
        if (!spec) {
          continue;
        }
        const message = tRef.current(spec.messageKey, spec.params);
        const options = {
          id: spec.toastId,
          duration: 5000,
          action: {
            label: tRef.current('bookings.notify.view'),
            onClick: () => navigateRef.current(`/bookings/${id}`),
          },
        };
        if (spec.level === 'success') {
          toast.success(message, options);
        } else if (spec.level === 'warning') {
          toast.warning(message, options);
        } else {
          toast.info(message, options);
        }
      }
    };

    const scheduleChange = (id: number) => {
      pendingIds.add(id);
      if (flushTimerRef.current !== null) {
        return;
      }
      flushTimerRef.current = window.setTimeout(() => {
        flushTimerRef.current = null;
        const ids = Array.from(pendingIds);
        pendingIds.clear();
        if (ids.length > 0) {
          void processChanges(ids);
        }
      }, CHANGE_DEBOUNCE_MS);
    };

    const run = async () => {
      while (!abort.signal.aborted) {
        const token = authToken.get();
        if (!token) {
          break;
        }
        setLiveStatus('connecting');
        try {
          const result = await openBookingStream(
            token,
            abort.signal,
            () => {
              reconnectAttempt = 0;
              setLiveStatus('connected');
              if (connectedOnce) {
                disconnectToastShown = false;
                toast.success(tRef.current('bookings.notify.liveReconnected'), { id: LIVE_TOAST_ID });
                void queryClient.invalidateQueries({ queryKey: ['bookings'] });
                void queryClient.invalidateQueries({ queryKey: ['notifications'] });
              }
              connectedOnce = true;
            },
            scheduleChange,
          );

          if (abort.signal.aborted) {
            break;
          }
          if (result === 'unauthorized') {
            try {
              await refreshAccessToken();
            } catch {
              setLiveStatus('disconnected');
              break;
            }
            continue;
          }
        } catch {
          if (abort.signal.aborted) {
            break;
          }
        }

        if (abort.signal.aborted) {
          break;
        }
        setLiveStatus('connecting');
        if (connectedOnce && !disconnectToastShown) {
          disconnectToastShown = true;
          toast.warning(tRef.current('bookings.notify.liveDisconnected'), { id: LIVE_TOAST_ID });
        }
        reconnectAttempt += 1;
        const delay = Math.min(MAX_RECONNECT_DELAY_MS, 1000 * 2 ** Math.min(reconnectAttempt - 1, 5));
        await sleep(delay, abort.signal);
      }
      setLiveStatus('disconnected');
    };

    void run();

    return () => {
      abort.abort();
      if (flushTimerRef.current !== null) {
        window.clearTimeout(flushTimerRef.current);
        flushTimerRef.current = null;
      }
      pendingIds.clear();
      setLiveStatus('disconnected');
    };
  }, [queryClient, userId, userRole]);
}
