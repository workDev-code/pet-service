import { BookingStatus } from '../../shared/types/domain';

export type BookingStatusFilter = 'ALL' | BookingStatus;
export type BookingSort = 'newest' | 'status';

export const BOOKING_PAGE_SIZE = 10;

/** Converts the UI filter to the optional `status` query parameter of the API. */
export function toBookingStatusParam(filter: BookingStatusFilter): BookingStatus | undefined {
  return filter === 'ALL' ? undefined : filter;
}
