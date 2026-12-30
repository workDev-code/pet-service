import { useMutation, useQuery } from '@tanstack/react-query';
import { Bell, CheckCheck } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import { TranslationKey } from '@/i18n/translations';
import { translateError, useI18n } from '@/i18n';
import { NotificationResponse } from '../../shared/types/domain';
import { formatDateTime } from '../../shared/utils/format';
import { listNotifications, markAllNotificationsRead, markNotificationRead } from './notificationsApi';

const NOTIFICATION_KEYS: Record<NotificationResponse['type'], TranslationKey> = {
  BOOKING_SUBMITTED: 'notifications.bookingSubmitted',
  NEW_BOOKING: 'notifications.newBooking',
  STAFF_ASSIGNED: 'notifications.staffAssigned',
  ASSIGNMENT_RECEIVED: 'notifications.assignmentReceived',
  BOOKING_COMPLETED: 'notifications.bookingCompleted',
  BOOKING_CANCELLED: 'notifications.bookingCancelled',
};

export function NotificationBell() {
  const navigate = useNavigate();
  const { t, locale } = useI18n();
  const { data, error } = useQuery({
    queryKey: ['notifications'],
    queryFn: listNotifications,
    refetchInterval: 30_000,
  });
  const readMutation = useMutation({
    mutationFn: markNotificationRead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });
  const readAllMutation = useMutation({
    mutationFn: markAllNotificationsRead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const unreadCount = data?.unreadCount ?? 0;
  const items = data?.items ?? [];

  function openNotification(notification: NotificationResponse) {
    if (!notification.read) {
      readMutation.mutate(notification.id);
    }
    navigate(`/bookings/${notification.bookingId}`);
  }

  function notificationText(notification: NotificationResponse) {
    return t(NOTIFICATION_KEYS[notification.type], {
      id: notification.bookingId,
      actor: notification.actorName ?? '',
      pet: notification.petName ?? '',
    });
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button variant="ghost" size="icon" className="relative" aria-label={t('notifications.title')}>
          <Bell />
          {unreadCount > 0 ? (
            <span className="absolute -right-0.5 -top-0.5 flex min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] font-semibold leading-4 text-white">
              {unreadCount > 99 ? '99+' : unreadCount}
            </span>
          ) : null}
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-[min(22rem,calc(100vw-2rem))] p-0">
        <DropdownMenuLabel className="flex items-center justify-between gap-3 px-3 py-2">
          <span>{t('notifications.title')}</span>
          <Button
            variant="ghost"
            size="sm"
            className="h-7 px-2 text-xs"
            disabled={unreadCount === 0 || readAllMutation.isPending}
            onClick={() => readAllMutation.mutate()}
          >
            <CheckCheck /> {t('notifications.markAllRead')}
          </Button>
        </DropdownMenuLabel>
        <DropdownMenuSeparator className="m-0" />
        {error ? (
          <p className="px-3 py-4 text-sm text-destructive">{translateError(error, t, 'notifications.loadError')}</p>
        ) : items.length === 0 ? (
          <p className="px-3 py-6 text-center text-sm text-muted-foreground">{t('notifications.empty')}</p>
        ) : (
          <div className="max-h-96 overflow-y-auto p-1">
            {items.map((notification) => (
              <DropdownMenuItem
                key={notification.id}
                className="items-start gap-3 px-2 py-2.5"
                onSelect={() => openNotification(notification)}
              >
                <span
                  className={`mt-1.5 size-2 shrink-0 rounded-full ${notification.read ? 'bg-transparent' : 'bg-primary'}`}
                  aria-hidden="true"
                />
                <span className="min-w-0 flex-1 whitespace-normal">
                  <span className={`block text-sm leading-snug ${notification.read ? 'text-muted-foreground' : 'font-medium'}`}>
                    {notificationText(notification)}
                  </span>
                  <span className="mt-1 block text-xs text-muted-foreground">
                    {formatDateTime(notification.createdAt, locale)}
                  </span>
                </span>
              </DropdownMenuItem>
            ))}
          </div>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
