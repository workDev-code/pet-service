import { useI18n } from '@/i18n';
import { Select } from '../../shared/components/Select';
import { BookingSort, BookingStatusFilter } from './bookingListUtils';

const STATUS_OPTIONS: BookingStatusFilter[] = ['ALL', 'PENDING', 'ASSIGNED', 'COMPLETED', 'CANCELLED'];

interface Props {
  statusFilter: BookingStatusFilter;
  onStatusFilterChange: (value: BookingStatusFilter) => void;
  sort: BookingSort;
  onSortChange: (value: BookingSort) => void;
  shown: number;
  total: number;
}

export function BookingListToolbar({
  statusFilter,
  onStatusFilterChange,
  sort,
  onSortChange,
  shown,
  total,
}: Props) {
  const { t } = useI18n();

  return (
    <div className="flex flex-col gap-3 border-b p-4 sm:flex-row sm:items-end sm:justify-between">
      <div className="flex flex-wrap items-end gap-3">
        <Select
          id="booking-status-filter"
          label={t('bookings.filterStatus')}
          value={statusFilter}
          onChange={(event) => onStatusFilterChange(event.target.value as BookingStatusFilter)}
          className="w-44"
        >
          {STATUS_OPTIONS.map((status) => (
            <option key={status} value={status}>
              {status === 'ALL' ? t('bookings.filterAllStatuses') : t(`bookings.status.${status}`)}
            </option>
          ))}
        </Select>
        <Select
          id="booking-sort"
          label={t('bookings.sortBy')}
          value={sort}
          onChange={(event) => onSortChange(event.target.value as BookingSort)}
          className="w-48"
        >
          <option value="newest">{t('bookings.sortNewest')}</option>
          <option value="status">{t('bookings.sortStatus')}</option>
        </Select>
      </div>
      <p className="text-xs text-muted-foreground">{t('bookings.showingCount', { shown, total })}</p>
    </div>
  );
}
