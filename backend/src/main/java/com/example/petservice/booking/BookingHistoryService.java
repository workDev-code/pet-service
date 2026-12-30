package com.example.petservice.booking;

import com.example.petservice.booking.BookingHistoryDtos.BookingHistoryResponse;
import com.example.petservice.user.User;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingHistoryService {
  private final BookingEventRepository events;

  public BookingHistoryService(BookingEventRepository events) {
    this.events = events;
  }

  public void record(
      Booking booking,
      BookingEventType type,
      BookingStatus fromStatus,
      BookingStatus toStatus,
      User actor,
      String fallbackActorName,
      User staff
  ) {
    BookingEvent event = new BookingEvent();
    event.setBookingId(booking.getId());
    event.setType(type);
    event.setFromStatus(fromStatus);
    event.setToStatus(toStatus);
    event.setActorUserId(actor == null ? null : actor.getId());
    event.setActorName(actor == null ? fallbackActorName : actor.getFullName());
    event.setActorRole(actor == null ? null : actor.getRole().name());
    event.setStaffUserId(staff == null ? null : staff.getId());
    event.setStaffName(staff == null ? null : staff.getFullName());
    events.save(event);
  }

  @Transactional(readOnly = true)
  public List<BookingHistoryResponse> list(Long bookingId) {
    return events.findByBookingIdOrderByCreatedAtAscIdAsc(bookingId).stream()
        .map(event -> new BookingHistoryResponse(
            event.getId(),
            event.getType(),
            event.getFromStatus(),
            event.getToStatus(),
            event.getActorUserId(),
            event.getActorName(),
            event.getActorRole(),
            event.getStaffUserId(),
            event.getStaffName(),
            event.getCreatedAt()
        ))
        .toList();
  }
}
