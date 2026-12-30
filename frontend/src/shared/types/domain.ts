export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type Role = 'CUSTOMER' | 'STAFF' | 'ADMIN';
export type BookingStatus = 'PENDING' | 'ASSIGNED' | 'COMPLETED' | 'CANCELLED';

export interface UserResponse {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  emailVerified?: boolean;
  createdAt: string;
}

export interface AuthResponse {
  token: string | null;
  refreshToken: string | null;
  user: UserResponse;
}

export interface MessageResponse {
  message: string;
}

export interface PetResponse {
  id: number;
  ownerId: number;
  name: string;
  species: string;
  breed?: string | null;
  weightKg: number;
  notes?: string | null;
  photoUrl?: string | null;
}

export interface ServiceCatalogResponse {
  id: number;
  name: string;
  description?: string | null;
  price: number;
  durationMinutes: number;
  active: boolean;
}

export interface StaffResponse {
  id: number;
  fullName: string;
  email: string;
}

export interface BookingResponse {
  id: number;
  customer: { id: number; fullName: string; email: string };
  pet: { id: number; name: string; species: string; breed?: string | null };
  service: { id: number; name: string; price: number; durationMinutes: number };
  assignedStaff?: { id: number; fullName: string; email: string } | null;
  scheduledAt: string;
  scheduledEndAt: string;
  durationMinutes: number;
  address: string;
  notes?: string | null;
  price: number;
  status: BookingStatus;
  createdAt: string;
  updatedAt: string;
}

export type NotificationType =
  | 'BOOKING_SUBMITTED'
  | 'NEW_BOOKING'
  | 'STAFF_ASSIGNED'
  | 'ASSIGNMENT_RECEIVED'
  | 'BOOKING_COMPLETED'
  | 'BOOKING_CANCELLED';

export interface NotificationResponse {
  id: number;
  bookingId: number;
  type: NotificationType;
  actorName?: string | null;
  petName?: string | null;
  read: boolean;
  createdAt: string;
}

export interface NotificationInboxResponse {
  items: NotificationResponse[];
  unreadCount: number;
}

export type SlotUnavailableReason = 'PAST' | 'PET_BUSY' | 'SERVICE_BUSY' | 'STAFF_BUSY';

export interface AvailabilitySlot {
  startAt: string;
  endAt: string;
  available: boolean;
  reason?: SlotUnavailableReason | null;
}

export interface AvailabilityResponse {
  date: string;
  zone: string;
  serviceId: number;
  durationMinutes: number;
  slots: AvailabilitySlot[];
}

export type BookingHistoryType = 'CREATED' | 'ASSIGNED' | 'COMPLETED' | 'CANCELLED';

export interface BookingHistoryResponse {
  id: number;
  type: BookingHistoryType;
  fromStatus?: BookingStatus | null;
  toStatus?: BookingStatus | null;
  actorUserId?: number | null;
  actorName: string;
  actorRole?: string | null;
  staffUserId?: number | null;
  staffName?: string | null;
  createdAt: string;
}

export interface BookingStatsResponse {
  total: number;
  pending: number;
  assigned: number;
  completed: number;
  cancelled: number;
}
