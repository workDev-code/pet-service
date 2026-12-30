import { useLocation } from 'react-router-dom';
import { Separator } from '@/components/ui/separator';
import { SidebarTrigger } from '@/components/ui/sidebar';
import { ThemeSwitch } from '@/components/theme-switch';
import { LanguageSwitch } from '@/components/language-switch';
import { useI18n } from '@/i18n';
import { useBookingLiveStatus } from '@/features/bookings/useBookingEvents';
import { NotificationBell } from '@/features/notifications/NotificationBell';
import { TranslationKey } from '@/i18n/translations';

function getPageTitleKey(pathname: string): TranslationKey {
  if (pathname === '/bookings') return 'nav.myBookings';
  if (pathname === '/bookings/new') return 'nav.newBooking';
  if (/^\/bookings\/\d+$/.test(pathname)) return 'nav.bookingDetails';
  if (pathname === '/pets') return 'nav.myPets';
  if (pathname === '/staff/bookings') return 'nav.assignedWork';
  if (pathname === '/admin/bookings') return 'nav.adminBookings';
  if (pathname === '/admin/customers') return 'nav.customers';
  if (pathname === '/admin/staff') return 'nav.staff';
  if (pathname === '/admin/deleted-users') return 'nav.deletedUsers';
  return 'app.name';
}

export function AppHeader() {
  const { pathname } = useLocation();
  const { t } = useI18n();

  return (
    <header className="sticky top-0 z-30 flex h-14 shrink-0 items-center gap-2 border-b bg-background/95 px-4 backdrop-blur supports-[backdrop-filter]:bg-background/80 lg:px-6">
      <SidebarTrigger className="-ml-1" label={t('nav.toggleSidebar')} />
      <Separator orientation="vertical" className="mr-1 data-[orientation=vertical]:h-4" />
      <h2 className="text-sm font-medium text-muted-foreground">{t(getPageTitleKey(pathname))}</h2>
      <div className="ml-auto flex items-center gap-1">
        <LiveIndicator />
        <NotificationBell />
        <LanguageSwitch />
        <ThemeSwitch />
      </div>
    </header>
  );
}

function LiveIndicator() {
  const status = useBookingLiveStatus();
  const { t } = useI18n();
  const dotClass =
    status === 'connected'
      ? 'bg-emerald-500'
      : status === 'connecting'
        ? 'bg-amber-500'
        : 'bg-muted-foreground/50';
  const label =
    status === 'connected'
      ? t('bookings.liveConnected')
      : status === 'connecting'
        ? t('bookings.liveConnecting')
        : t('bookings.liveDisconnected');

  return (
    <span
      className="mr-1 hidden items-center gap-1.5 text-xs text-muted-foreground sm:inline-flex"
      title={label}
      aria-label={label}
    >
      <span className={`h-2 w-2 rounded-full ${dotClass}`} aria-hidden="true" />
      <span className="hidden md:inline">{label}</span>
    </span>
  );
}
