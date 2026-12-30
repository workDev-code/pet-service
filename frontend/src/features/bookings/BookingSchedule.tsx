import { useI18n } from '@/i18n';
import { BookingResponse } from '../../shared/types/domain';
import { formatDateTime, formatDurationMinutes, formatTime } from '../../shared/utils/format';

type ScheduleSource = Pick<BookingResponse, 'scheduledAt' | 'scheduledEndAt' | 'durationMinutes'>;

interface Props {
  booking: ScheduleSource;
}

export function BookingSchedule({ booking }: Props) {
  const { t, locale } = useI18n();
  const endAt = booking.scheduledEndAt;

  return (
    <div className="min-w-44 space-y-1">
      <p className="text-sm font-medium">{formatDateTime(booking.scheduledAt, locale)}</p>
      <p className="text-xs text-muted-foreground">
        {formatDurationMinutes(booking.durationMinutes, t)} · {t('schedule.endsAt', { time: formatTime(endAt, locale) })}
      </p>
    </div>
  );
}

export function BookingScheduleTimeline({ booking }: Props) {
  const { t, locale } = useI18n();
  const endAt = booking.scheduledEndAt;

  return (
    <div className="grid gap-3 sm:grid-cols-3">
      <ScheduleStep label={t('schedule.start')} value={formatDateTime(booking.scheduledAt, locale)} />
      <ScheduleStep label={t('schedule.duration')} value={formatDurationMinutes(booking.durationMinutes, t)} />
      <ScheduleStep label={t('schedule.end')} value={formatDateTime(endAt, locale)} />
    </div>
  );
}

function ScheduleStep({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border bg-muted/40 px-4 py-3">
      <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{label}</p>
      <p className="mt-1 text-sm font-semibold">{value}</p>
    </div>
  );
}
