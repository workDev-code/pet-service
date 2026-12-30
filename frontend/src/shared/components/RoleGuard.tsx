import { Navigate, Outlet } from 'react-router-dom';
import { Role } from '../types/domain';
import { useCurrentUser } from '../hooks/useCurrentUser';
import { useI18n } from '@/i18n';

export function RoleGuard({ roles }: { roles: Role[] }) {
  const { data: user, isLoading } = useCurrentUser();
  const { t } = useI18n();

  if (isLoading) {
    return <div className="p-8 text-sm text-muted-foreground">{t('common.loading')}</div>;
  }

  if (!user || !roles.includes(user.role)) {
    return <Navigate to="/bookings" replace />;
  }

  return <Outlet />;
}
