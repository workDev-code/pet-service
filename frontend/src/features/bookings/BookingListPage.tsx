import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { useI18n } from '@/i18n';
import { BookingStats } from '../../shared/components/BookingStats';
import { DataTable } from '../../shared/components/DataTable';
import { PageHeader } from '../../shared/components/PageHeader';
import { Pagination } from '../../shared/components/Pagination';
import { StatusBadge } from '../../shared/components/StatusBadge';
import { useCurrentUser } from '../../shared/hooks/useCurrentUser';
import { useClampPage, usePagination } from '../../shared/hooks/usePagination';
import { BookingResponse } from '../../shared/types/domain';
import { formatDateTime } from '../../shared/utils/format';
import { BookingListToolbar } from './BookingListToolbar';
import { BOOKING_PAGE_SIZE, BookingSort, BookingStatusFilter, toBookingStatusParam } from './bookingListUtils';
import { BookingSchedule } from './BookingSchedule';
import { getBookingStats, listBookings } from './bookingsApi';
import { BOOKINGS_REFETCH_INTERVAL } from './useBookingEvents';

export function BookingListPage() {
  const { data: user } = useCurrentUser();
  const { t } = useI18n();
  const [statusFilter, setStatusFilter] = useState<BookingStatusFilter>('ALL');
  const [sort, setSort] = useState<BookingSort>('newest');
  const { page, setPage } = usePagination();
  const { data: pageData, isLoading, error } = useQuery({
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

  return (
    <div className="space-y-6">
      <PageHeader title={t('bookings.title')} description={t('bookings.description')}>
        {user?.role === 'CUSTOMER' ? (
          <Button asChild>
            <Link to="/bookings/new">
              <Plus /> {t('nav.newBooking')}
            </Link>
          </Button>
        ) : null}
      </PageHeader>

      {isLoading ? (
        <p className="text-sm text-muted-foreground">{t('common.loading')}</p>
      ) : error ? (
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
              <BookingTable
                bookings={bookings}
                emptyText={statusFilter !== 'ALL' ? t('bookings.emptyFiltered') : t('bookings.empty')}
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

export function BookingTable({ bookings, emptyText }: { bookings: BookingResponse[]; emptyText?: string }) {
  const { t, locale } = useI18n();
  return (
    <DataTable
      data={bookings}
      emptyText={emptyText ?? t('bookings.empty')}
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
        { key: 'staff', header: t('bookings.colStaff'), render: (row) => row.assignedStaff?.fullName ?? <span className="text-muted-foreground">{t('common.unassigned')}</span> },
        { key: 'status', header: t('bookings.colStatus'), render: (row) => <StatusBadge status={row.status} /> },
      ]}
    />
  );
}
