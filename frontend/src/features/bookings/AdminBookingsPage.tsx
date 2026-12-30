import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { FormEvent, useState } from 'react';
import { Link } from 'react-router-dom';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { translateError, useI18n } from '@/i18n';
import { BookingStats } from '../../shared/components/BookingStats';
import { DataTable } from '../../shared/components/DataTable';
import { PageHeader } from '../../shared/components/PageHeader';
import { Pagination } from '../../shared/components/Pagination';
import { Select } from '../../shared/components/Select';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { useClampPage, usePagination } from '../../shared/hooks/usePagination';
import { BookingResponse } from '../../shared/types/domain';
import { formatDateTime } from '../../shared/utils/format';
import { listStaff } from '../staff/staffApi';
import { BookingListToolbar } from './BookingListToolbar';
import { BOOKING_PAGE_SIZE, BookingSort, BookingStatusFilter, toBookingStatusParam } from './bookingListUtils';
import { BookingSchedule } from './BookingSchedule';
import { assignBooking, getBookingStats, listBookings } from './bookingsApi';
import { BOOKINGS_REFETCH_INTERVAL, markOwnBookingChange } from './useBookingEvents';

export function AdminBookingsPage() {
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
  const { data: stats } = useQuery({
    queryKey: ['bookings', 'stats'],
    queryFn: getBookingStats,
    refetchInterval: BOOKINGS_REFETCH_INTERVAL,
  });
  useClampPage(page, pageData?.totalPages, setPage);
  const bookings = pageData?.content ?? [];
  const totalElements = pageData?.totalElements ?? 0;
  const { data: staff = [] } = useQuery({ queryKey: ['staff'], queryFn: listStaff });
  const mutation = useMutation({
    mutationFn: ({ bookingId, staffId }: { bookingId: number; staffId: number }) => assignBooking(bookingId, staffId),
    onSuccess: (booking) => {
      markOwnBookingChange(booking.id);
      return queryClient.invalidateQueries({ queryKey: ['bookings'] });
    },
  });

  function handleAssign(event: FormEvent<HTMLFormElement>, bookingId: number) {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);
    const staffId = Number(formData.get('staffId'));
    if (staffId) mutation.mutate({ bookingId, staffId });
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('nav.adminBookings')} description={t('bookings.description')} />

      {mutation.error ? (
        <div className="rounded-lg border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive">
          {translateError(mutation.error, t, 'bookings.assignError')}
        </div>
      ) : null}

      {isLoading ? (
        <p className="text-sm text-muted-foreground">{t('common.loading')}</p>
      ) : loadError ? (
        <p className="text-sm text-destructive">{t('bookings.loadError')}</p>
      ) : (
        <>
          <BookingStats stats={stats} />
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
                emptyText={statusFilter !== 'ALL' ? t('bookings.emptyFiltered') : t('bookings.empty')}
                columns={[
                  {
                    key: 'id',
                    header: t('bookings.colId'),
                    render: (row) => (
                      <Link className="font-medium text-foreground underline-offset-4 hover:underline" to={'/bookings/' + row.id}>
                        #{row.id}
                      </Link>
                    ),
                  },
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
                    key: 'assign',
                    header: t('bookings.colAssign'),
                    render: (row: BookingResponse) => (
                      <form className="flex items-end gap-2" onSubmit={(event) => handleAssign(event, row.id)}>
                        <Select
                          key={row.id + '-' + (row.assignedStaff?.id ?? 'none')}
                          label={t('bookings.colStaff')}
                          name="staffId"
                          defaultValue={row.assignedStaff?.id ?? ''}
                          className="w-40"
                        >
                          <option value="">{t('bookings.assignSelect')}</option>
                          {staff.map((person) => <option key={person.id} value={person.id}>{person.fullName}</option>)}
                        </Select>
                        <Button
                          type="submit"
                          size="sm"
                          className="h-9"
                          disabled={mutation.isPending && mutation.variables?.bookingId === row.id}
                        >
                          {t('bookings.assign')}
                        </Button>
                      </form>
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
        </>
      )}
    </div>
  );
}
