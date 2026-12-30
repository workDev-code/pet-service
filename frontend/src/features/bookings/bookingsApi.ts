import { apiClient } from '../../shared/api/apiClient';
import {
  AvailabilityResponse,
  BookingHistoryResponse,
  BookingResponse,
  BookingStatsResponse,
  BookingStatus,
  PageResponse,
} from '../../shared/types/domain';

export interface CreateBookingPayload {
  petId: number;
  serviceId: number;
  scheduledAt: string;
  address: string;
  notes?: string;
}

export interface ListBookingsParams {
  page?: number;
  size?: number;
  status?: BookingStatus;
  sort?: 'newest' | 'status';
}

export async function listBookings(params: ListBookingsParams = {}) {
  const { data } = await apiClient.get<PageResponse<BookingResponse>>('/bookings', { params });
  return data;
}

export async function getBookingStats() {
  const { data } = await apiClient.get<BookingStatsResponse>('/bookings/stats');
  return data;
}

export async function getBooking(id: number) {
  const { data } = await apiClient.get<BookingResponse>(`/bookings/${id}`);
  return data;
}

export async function createBooking(payload: CreateBookingPayload) {
  const { data } = await apiClient.post<BookingResponse>('/bookings', payload);
  return data;
}

export async function assignBooking(id: number, staffId: number) {
  const { data } = await apiClient.patch<BookingResponse>(`/bookings/${id}/assign`, { staffId });
  return data;
}

export async function updateBookingStatus(id: number, status: BookingStatus) {
  const { data } = await apiClient.patch<BookingResponse>(`/bookings/${id}/status`, { status });
  return data;
}

export async function getAvailability(params: { date: string; serviceId: number; petId?: number; staffId?: number }) {
  const { data } = await apiClient.get<AvailabilityResponse>('/availability', { params });
  return data;
}

export async function getBookingHistory(id: number) {
  const { data } = await apiClient.get<BookingHistoryResponse[]>(`/bookings/${id}/history`);
  return data;
}
