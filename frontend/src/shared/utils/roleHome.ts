import { Role } from '../types/domain';

export function getRoleHomePath(role: Role) {
  if (role === 'ADMIN') {
    return '/admin/bookings';
  }

  if (role === 'STAFF') {
    return '/staff/bookings';
  }

  return '/bookings';
}
