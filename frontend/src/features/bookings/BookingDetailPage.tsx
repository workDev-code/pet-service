import { useMutation, useQuery } from '@tanstack/react-query';
import { AxiosError } from 'axios';
import { ArrowLeft, Check, X } from 'lucide-react';
import { useNavigate, useParams } from 'react-router-dom';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { Card, CardAction, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { translateError, useI18n } from '@/i18n';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { useCurrentUser } from '../../shared/hooks/useCurrentUser';
import { BookingStatus } from '../../shared/types/domain';
import { formatCurrency, formatDateTime } from '../../shared/utils/format';
import { BookingScheduleTimeline } from './BookingSchedule';
import { getBooking, getBookingHistory, updateBookingStatus } from './bookingsApi';
import { BOOKINGS_REFETCH_INTERVAL, markOwnBookingChange } from './useBookingEvents';
import { BookingHistoryResponse } from '../../shared/types/domain';

export function BookingDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { t, locale } = useI18n();
  const bookingId = Number(id);
  const { data: user } = useCurrentUser();
  const { data: booking, isLoading, error: loadError } = useQuery({
    queryKey: ['booking', bookingId],
    queryFn: () => getBooking(bookingId),
    enabled: Number.isFinite(bookingId),
    refetchInterval: BOOKINGS_REFETCH_INTERVAL,
  });
  const { data: history = [] } = useQuery({
    queryKey: ['booking-history', bookingId],
    queryFn: () => getBookingHistory(bookingId),
    enabled: Number.isFinite(bookingId) && Boolean(booking),
  });
  const mutation = useMutation({
    mutationFn: (status: BookingStatus) => updateBookingStatus(bookingId, status),
    onSuccess: (updated) => {
      markOwnBookingChange(updated.id);
      queryClient.invalidateQueries({ queryKey: ['bookings'] });
      queryClient.invalidateQueries({ queryKey: ['booking', bookingId] });
      queryClient.invalidateQueries({ queryKey: ['booking-history', bookingId] });
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
    },
  });

  function changeStatus(status: BookingStatus) {
    const confirmMessage = status === 'COMPLETED' ? t('bookingDetail.confirmComplete') : t('bookingDetail.confirmCancel');
    if (window.confirm(confirmMessage)) {
      mutation.mutate(status);
    }
  }

  if (isLoading) return <p className="text-sm text-muted-foreground">{t('common.loading')}</p>;
  if (!booking) {
    const status = loadError instanceof AxiosError ? loadError.response?.status : undefined;
    return (
      <div className="space-y-4">
        <Button variant="outline" size="sm" onClick={() => navigate(-1)}>
          <ArrowLeft /> {t('common.back')}
        </Button>
        <p className="text-sm text-muted-foreground">
          {status === 403 ? t('bookingDetail.forbidden') : t('bookingDetail.notFound')}
        </p>
      </div>
    );
  }

  const isActive = booking.status !== 'CANCELLED' && booking.status !== 'COMPLETED';
  const canCancel = (user?.role === 'CUSTOMER' && isActive) || (user?.role === 'ADMIN' && isActive);
  const canComplete = (user?.role === 'STAFF' && booking.status === 'ASSIGNED') || (user?.role === 'ADMIN' && isActive);
  const canStaffCancel = user?.role === 'STAFF' && booking.status === 'ASSIGNED';
  const hasActions = canCancel || canComplete || canStaffCancel;

  return (
    <div className="mx-auto max-w-4xl space-y-5">
      <Button className="w-fit" variant="outline" size="sm" onClick={() => navigate(-1)}>
        <ArrowLeft /> {t('common.back')}
      </Button>

      <Card className="gap-0 py-0">
        <CardHeader className="border-b px-6 py-5">
          <div className="space-y-1">
            <CardTitle className="text-xl">{t('bookingDetail.title', { id: booking.id })}</CardTitle>
            <CardDescription>{booking.pet.name} · {booking.service.name}</CardDescription>
          </div>
          <CardAction>
            <StatusBadge status={booking.status} />
          </CardAction>
        </CardHeader>

        <CardContent className="space-y-6 px-6 py-5">
          <BookingScheduleTimeline booking={booking} />

          <dl className="grid gap-x-8 gap-y-4 text-sm sm:grid-cols-2">
            <Detail label={t('bookingDetail.customer')} value={booking.customer.fullName} />
            <Detail label={t('bookingDetail.staff')} value={booking.assignedStaff?.fullName ?? t('common.unassigned')} />
            <Detail label={t('bookingDetail.price')} value={formatCurrency(booking.price ?? booking.service.price, locale)} />
            <Detail label={t('bookingDetail.address')} value={booking.address} />
            <div className="sm:col-span-2">
              <Detail label={t('bookingDetail.notes')} value={booking.notes || t('common.none')} />
            </div>
          </dl>
        </CardContent>

        {hasActions ? (
          <CardFooter className="flex flex-wrap items-center gap-2 border-t px-6 py-4">
            {canComplete ? (
              <Button disabled={mutation.isPending} onClick={() => changeStatus('COMPLETED')}>
                <Check /> {t('bookingDetail.markCompleted')}
              </Button>
            ) : null}
            {canCancel ? (
              <Button variant="destructive" disabled={mutation.isPending} onClick={() => changeStatus('CANCELLED')}>
                <X /> {t('bookingDetail.cancelBooking')}
              </Button>
            ) : null}
            {canStaffCancel ? (
              <Button variant="destructive" disabled={mutation.isPending} onClick={() => changeStatus('CANCELLED')}>
                <X /> {t('bookingDetail.cancel')}
              </Button>
            ) : null}
            {mutation.error ? (
              <p className="w-full text-sm text-destructive">{translateError(mutation.error, t, 'bookingDetail.error')}</p>
            ) : null}
          </CardFooter>
        ) : mutation.error ? (
          <CardFooter className="border-t px-6 py-4">
            <p className="text-sm text-destructive">{translateError(mutation.error, t, 'bookingDetail.error')}</p>
          </CardFooter>
        ) : null}
      </Card>

      <Card className="gap-0 py-0">
        <CardHeader className="border-b px-6 py-5">
          <CardTitle className="text-base">{t('bookingDetail.history')}</CardTitle>
          <CardDescription>{t('bookingDetail.historyDesc')}</CardDescription>
        </CardHeader>
        <CardContent className="px-6 py-5">
          {history.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('bookingDetail.noHistory')}</p>
          ) : (
            <ol className="space-y-4">
              {history.map((event, index) => (
                <li key={event.id} className="relative flex gap-3 ps-1">
                  <span className="mt-1.5 flex size-2 shrink-0 rounded-full bg-primary" aria-hidden="true" />
                  {index < history.length - 1 ? (
                    <span className="absolute left-[0.7rem] top-4 h-[calc(100%+0.4rem)] w-px bg-border" aria-hidden="true" />
                  ) : null}
                  <div className="min-w-0 flex-1">
                    <p className="text-sm">{describeHistory(event, t)}</p>
                    <p className="mt-0.5 text-xs text-muted-foreground">{formatDateTime(event.createdAt, locale)}</p>
                  </div>
                </li>
              ))}
            </ol>
          )}
        </CardContent>
      </Card>
    </div>
  );
}

function describeHistory(
  event: BookingHistoryResponse,
  t: ReturnType<typeof useI18n>['t'],
) {
  if (event.type === 'ASSIGNED') {
    return t('history.assigned', { actor: event.actorName, staff: event.staffName ?? '' });
  }
  if (event.type === 'COMPLETED') {
    return t('history.completed', { actor: event.actorName });
  }
  if (event.type === 'CANCELLED') {
    return t('history.cancelled', { actor: event.actorName });
  }
  return t('history.created', { actor: event.actorName });
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div className="space-y-1">
      <dt className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{label}</dt>
      <dd className="text-sm text-foreground">{value}</dd>
    </div>
  );
}
