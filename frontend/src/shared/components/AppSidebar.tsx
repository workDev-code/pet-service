import {
  CalendarDays,
  ChevronsUpDown,
  LogOut,
  Moon,
  PawPrint,
  Plus,
  RotateCcw,
  Scissors,
  ShieldOff,
  Sun,
  UserCog,
  Users,
} from 'lucide-react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { queryClient } from '@/app/queryClient';
import { logout as logoutApi, logoutAll } from '@/features/auth/authApi';
import { useCurrentUser } from '@/shared/hooks/useCurrentUser';
import { useTheme } from '@/context/theme-provider';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarGroup,
  SidebarGroupLabel,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarRail,
  useSidebar,
} from '@/components/ui/sidebar';
import { getDisplayNameInitials } from '@/lib/utils';
import { useI18n } from '@/i18n';
import { TranslationKey } from '@/i18n/translations';
import { Role } from '../types/domain';

type NavItem = {
  titleKey: TranslationKey;
  url: string;
  icon: typeof CalendarDays;
};

const NAV_ITEMS: Record<Role, NavItem[]> = {
  CUSTOMER: [
    { titleKey: 'nav.myBookings', url: '/bookings', icon: CalendarDays },
    { titleKey: 'nav.newBooking', url: '/bookings/new', icon: Plus },
    { titleKey: 'nav.myPets', url: '/pets', icon: PawPrint },
  ],
  STAFF: [{ titleKey: 'nav.assignedWork', url: '/staff/bookings', icon: Scissors }],
  ADMIN: [
    { titleKey: 'nav.adminBookings', url: '/admin/bookings', icon: CalendarDays },
    { titleKey: 'nav.customers', url: '/admin/customers', icon: Users },
    { titleKey: 'nav.staff', url: '/admin/staff', icon: UserCog },
    { titleKey: 'nav.deletedUsers', url: '/admin/deleted-users', icon: RotateCcw },
  ],
};

function isNavActive(url: string, pathname: string) {
  if (url === '/bookings') {
    return pathname === '/bookings' || /^\/bookings\/\d+$/.test(pathname);
  }
  if (url === '/admin/bookings') {
    return pathname === '/admin/bookings' || /^\/bookings\/\d+$/.test(pathname);
  }
  return pathname === url || pathname.startsWith(url + '/');
}

export function AppSidebar() {
  const { data: user } = useCurrentUser();
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const { isMobile, setOpenMobile } = useSidebar();
  const { theme, setTheme } = useTheme();
  const { t } = useI18n();
  const items = user ? NAV_ITEMS[user.role] : [];

  async function handleLogout() {
    await logoutApi();
    queryClient.clear();
    navigate('/login');
  }

  async function handleLogoutAll() {
    try {
      await logoutAll();
    } catch {
      // Tokens are cleared locally even if the request fails.
    }
    queryClient.clear();
    navigate('/login');
  }

  const initials = user ? getDisplayNameInitials(user.fullName) : '?';

  return (
    <Sidebar collapsible="icon">
      <SidebarHeader>
        <SidebarMenu>
          <SidebarMenuItem>
            <SidebarMenuButton size="lg" asChild>
              <Link to="/" onClick={() => setOpenMobile(false)}>
                <div className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-primary text-primary-foreground">
                  <PawPrint className="size-4" />
                </div>
                <div className="grid flex-1 text-start text-sm leading-tight">
                  <span className="truncate font-semibold">{t('app.name')}</span>
                  <span className="truncate text-xs text-muted-foreground">{t('app.tagline')}</span>
                </div>
              </Link>
            </SidebarMenuButton>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarHeader>

      <SidebarContent>
        <SidebarGroup>
          <SidebarGroupLabel>{t('nav.menu')}</SidebarGroupLabel>
          <SidebarMenu>
            {items.map((item) => (
              <SidebarMenuItem key={item.url}>
                <SidebarMenuButton
                  asChild
                  tooltip={t(item.titleKey)}
                  isActive={isNavActive(item.url, pathname)}
                >
                  <Link to={item.url} onClick={() => setOpenMobile(false)}>
                    <item.icon />
                    <span>{t(item.titleKey)}</span>
                  </Link>
                </SidebarMenuButton>
              </SidebarMenuItem>
            ))}
          </SidebarMenu>
        </SidebarGroup>
      </SidebarContent>

      <SidebarFooter>
        <SidebarMenu>
          <SidebarMenuItem>
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <SidebarMenuButton size="lg" className="data-[state=open]:bg-sidebar-accent data-[state=open]:text-sidebar-accent-foreground">
                  <Avatar className="h-8 w-8 rounded-lg">
                    <AvatarFallback className="rounded-lg text-xs">{initials}</AvatarFallback>
                  </Avatar>
                  <div className="grid flex-1 text-start text-sm leading-tight">
                    <span className="truncate font-semibold">{user?.fullName ?? t('common.account')}</span>
                    <span className="truncate text-xs text-muted-foreground">{user?.email ?? ''}</span>
                  </div>
                  <ChevronsUpDown className="ms-auto size-4" />
                </SidebarMenuButton>
              </DropdownMenuTrigger>
              <DropdownMenuContent
                className="min-w-56 rounded-lg"
                side={isMobile ? 'bottom' : 'right'}
                align="end"
                sideOffset={4}
              >
                <DropdownMenuLabel className="p-0 font-normal">
                  <div className="flex items-center gap-2 px-1 py-1.5 text-start text-sm">
                    <Avatar className="h-8 w-8 rounded-lg">
                      <AvatarFallback className="rounded-lg text-xs">{initials}</AvatarFallback>
                    </Avatar>
                    <div className="grid flex-1 text-start text-sm leading-tight">
                      <span className="truncate font-semibold">{user?.fullName}</span>
                      <span className="truncate text-xs text-muted-foreground">{user?.email}</span>
                    </div>
                  </div>
                </DropdownMenuLabel>
                <DropdownMenuSeparator />
                <DropdownMenuLabel className="text-xs font-medium text-muted-foreground">
                  {t('common.theme')}
                </DropdownMenuLabel>
                <DropdownMenuItem onClick={() => setTheme('light')}>
                  <Sun /> {t('common.light')} {theme === 'light' ? '✓' : ''}
                </DropdownMenuItem>
                <DropdownMenuItem onClick={() => setTheme('dark')}>
                  <Moon /> {t('common.dark')} {theme === 'dark' ? '✓' : ''}
                </DropdownMenuItem>
                <DropdownMenuItem onClick={() => setTheme('system')}>
                  <PawPrint /> {t('common.system')} {theme === 'system' ? '✓' : ''}
                </DropdownMenuItem>
                <DropdownMenuSeparator />
                <DropdownMenuItem onClick={handleLogoutAll}>
                  <ShieldOff /> {t('auth.logoutAll')}
                </DropdownMenuItem>
                <DropdownMenuItem variant="destructive" onClick={handleLogout}>
                  <LogOut /> {t('common.logout')}
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarFooter>
      <SidebarRail label={t('nav.toggleSidebar')} />
    </Sidebar>
  );
}
