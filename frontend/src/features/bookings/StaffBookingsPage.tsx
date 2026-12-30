import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { Check, X } from 'lucide-react';
import { useState } from 'react';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { translateError, useI18n } from '@/i18n';
import { DataTable } from '../../shared/components/DataTable';
import { PageHeader } from '../../shared/components/PageHeader';
import { Pagination } from '../../shared/components/Pagination';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { useClampPage, usePagination } from '../../shared/hooks/usePagination';
import { BookingResponse, BookingStatus } from '../../shared/types/domain';
import { formatDateTime } from '../../shared/utils/format';
import { BookingListToolbar } from './BookingListToolbar';
import { BOOKING_PAGE_SIZE, BookingSort, BookingStatusFilter, toBookingStatusParam } from './bookingListUtils';
import { BookingSchedule } from './BookingSchedule';
import { listBookings, updateBookingStatus } from './bookingsApi';
import { BOOKINGS_REFETCH_INTERVAL, markOwnBookingChange } from './useBookingEvents';

export function StaffBookingsPage() {
  const { t, locale } = useI18n();
  const [statusFilter, setStatusFilter] = useState<BookingStatusFilter>('ALL');
  const [sort, setSort] = useState<BookingSort>('newest');
  const { page, setPage } = usePagination();
  const { data: pageData, isLoading, error: loadError } = useQuery({
    queryKey: ['bookings', { page, size: BOOKING_PAGE_SIZE, status: statusFilter, sort }],
    queryFn: () => listBookings({
      page,
      size: BOOKING_PAGE_SIZE,
      status: toBookingStatusParam(statusFilter),
      sort,
    }),
    placeholderData: keepPreviousData,
    refetchInterval: BOOKINGS_REFETCH_INTERVAL,
  });
  useClampPage(page, pageData?.totalPages, setPage);
  const bookings = pageData?.content ?? [];
  const totalElements = pageData?.totalElements ?? 0;
  const mutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: BookingStatus }) => updateBookingStatus(id, status),
    onSuccess: (booking) => {
      markOwnBookingChange(booking.id);
      return queryClient.invalidateQueries({ queryKey: ['bookings'] });
    },
  });

  function updateStatus(id: number, status: BookingStatus) {
    const confirmMessage = status === 'COMPLETED' ? t('bookingDetail.confirmComplete') : t('bookingDetail.confirmCancel');
    if (window.confirm(confirmMessage)) {
      mutation.mutate({ id, status });
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('staff.title')} description={t('staff.description')} />

      {mutation.error ? (
        <div className="rounded-lg border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive">
          {translateError(mutation.error, t, 'bookingDetail.error')}
        </div>
      ) : null}

      {isLoading ? (
        <p className="text-sm text-muted-foreground">{t('common.loading')}</p>
      ) : loadError ? (
        <p className="text-sm text-destructive">{t('bookings.loadError')}</p>
      ) : (
        <Card className="gap-0 py-0">
          <CardContent className="p-0">
            <BookingListToolbar
              statusFilter={statusFilter}
              onStatusFilterChange={(value) => { setStatusFilter(value); setPage(0); }}
              sort={sort}
              onSortChange={(value) => { setSort(value); setPage(0); }}
              shown={bookings.length}
              total={totalElements}
            />
            <DataTable
              data={bookings}
              emptyText={statusFilter !== 'ALL' ? t('bookings.emptyFiltered') : t('staff.empty')}
              columns={[
                { key: 'id', header: t('bookings.colId'), render: (row) => <span className="font-medium">#{row.id}</span> },
                {
                  key: 'customer',
                  header: t('bookings.colCustomer'),
                  render: (row) => (
                    <div>
                      <p className="font-medium">{row.customer.fullName}</p>
                      <p className="text-xs text-muted-foreground">{row.customer.email}</p>
                    </div>
                  ),
                },
                {
                  key: 'pet',
                  header: t('bookings.colPet'),
                  render: (row) => (
                    <div>
                      <p className="font-medium">{row.pet.name}</p>
                      <p className="text-xs text-muted-foreground">{row.pet.species}</p>
                    </div>
                  ),
                },
                { key: 'service', header: t('bookings.colService'), render: (row) => row.service.name },
                { key: 'schedule', header: t('bookings.colSchedule'), render: (row) => <BookingSchedule booking={row} /> },
                {
                  key: 'created',
                  header: t('bookings.colCreated'),
                  render: (row) => (
                    <span className="whitespace-nowrap text-sm text-muted-foreground">
                      {formatDateTime(row.createdAt, locale)}
                    </span>
                  ),
                },
                { key: 'status', header: t('bookings.colStatus'), render: (row) => <StatusBadge status={row.status} /> },
                {
                  key: 'actions',
                  header: t('common.actions'),
                  render: (row: BookingResponse) => row.status === 'ASSIGNED' ? (
                    <div className="flex gap-2">
                      <Button
                        size="sm"
                        disabled={mutation.isPending && mutation.variables?.id === row.id}
                        onClick={() => updateStatus(row.id, 'COMPLETED')}
                      >
                        <Check /> {t('staff.complete')}
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        className="text-destructive hover:text-destructive"
                        disabled={mutation.isPending && mutation.variables?.id === row.id}
                        onClick={() => updateStatus(row.id, 'CANCELLED')}
                      >
                        <X /> {t('bookingDetail.cancel')}
                      </Button>
                    </div>
                  ) : (
                    <span className="text-xs text-muted-foreground">{t('staff.noAction')}</span>
                  ),
                },
              ]}
            />
            <Pagination
              page={page}
              totalPages={pageData?.totalPages ?? 0}
              totalElements={totalElements}
              size={BOOKING_PAGE_SIZE}
              onPageChange={setPage}
            />
          </CardContent>
        </Card>
      )}
    </div>
  );
}
