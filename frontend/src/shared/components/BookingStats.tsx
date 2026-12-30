import { CalendarCheck, CalendarClock, CircleCheck, Hourglass } from 'lucide-react';
import { Card, CardContent } from '@/components/ui/card';
import { useI18n } from '@/i18n';
import { BookingStatsResponse } from '../types/domain';

export function BookingStats({ stats }: { stats?: BookingStatsResponse }) {
  const { t } = useI18n();
  const cards = [
    { label: t('bookings.statTotal'), value: stats?.total ?? 0, icon: CalendarClock, className: 'text-sky-600 dark:text-sky-400' },
    { label: t('bookings.statPending'), value: stats?.pending ?? 0, icon: Hourglass, className: 'text-amber-600 dark:text-amber-400' },
    { label: t('bookings.statAssigned'), value: stats?.assigned ?? 0, icon: CalendarCheck, className: 'text-indigo-600 dark:text-indigo-400' },
    { label: t('bookings.statCompleted'), value: stats?.completed ?? 0, icon: CircleCheck, className: 'text-emerald-600 dark:text-emerald-400' },
  ];

  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {cards.map((stat) => (
        <Card key={stat.label} className="gap-0 py-4">
          <CardContent className="flex items-center justify-between px-4">
            <div className="space-y-1">
              <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{stat.label}</p>
              <p className="text-2xl font-semibold tabular-nums">{stat.value}</p>
            </div>
            <div className="flex size-10 items-center justify-center rounded-lg bg-muted">
              <stat.icon className={'size-5 ' + stat.className} />
            </div>
          </CardContent>
        </Card>
      ))}
    </div>
  );
}
