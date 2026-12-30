package com.example.petservice.booking;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.BookingStatsResponse;
import com.example.petservice.common.PageRequests;
import com.example.petservice.common.PageResponse;
import com.example.petservice.user.Role;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only paginated booking queries (list + stats) scoped by the caller's role. */
@Service
public class BookingQueryService {
  private final BookingRepository bookings;
  private final BookingMapper mapper;

  public BookingQueryService(BookingRepository bookings, BookingMapper mapper) {
    this.bookings = bookings;
    this.mapper = mapper;
  }

  @Transactional(readOnly = true)
  public PageResponse<BookingResponse> list(
      CurrentUser currentUser,
      BookingStatus status,
      BookingSort sort,
      int page,
      int size
  ) {
    Long customerId = currentUser.role() == Role.CUSTOMER ? currentUser.id() : null;
    Long staffId = currentUser.role() == Role.STAFF ? currentUser.id() : null;
    Pageable pageable = PageRequests.of(page, size);
    Page<Booking> visible = sort == BookingSort.STATUS
        ? bookings.searchByStatus(customerId, staffId, status, pageable)
        : bookings.searchNewest(customerId, staffId, status, pageable);
    return PageResponse.from(visible, mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public BookingStatsResponse stats(CurrentUser currentUser) {
    Long customerId = currentUser.role() == Role.CUSTOMER ? currentUser.id() : null;
    Long staffId = currentUser.role() == Role.STAFF ? currentUser.id() : null;
    Map<BookingStatus, Long> counts = new EnumMap<>(BookingStatus.class);
    for (Object[] row : bookings.countByStatus(customerId, staffId)) {
      counts.put((BookingStatus) row[0], ((Number) row[1]).longValue());
    }
    long pending = counts.getOrDefault(BookingStatus.PENDING, 0L);
    long assigned = counts.getOrDefault(BookingStatus.ASSIGNED, 0L);
    long completed = counts.getOrDefault(BookingStatus.COMPLETED, 0L);
    long cancelled = counts.getOrDefault(BookingStatus.CANCELLED, 0L);
    return new BookingStatsResponse(pending + assigned + completed + cancelled, pending, assigned, completed, cancelled);
  }
}
