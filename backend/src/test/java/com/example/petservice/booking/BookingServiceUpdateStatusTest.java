package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.UpdateBookingStatusRequest;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.common.ForbiddenException;
import com.example.petservice.notification.NotificationService;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookingServiceUpdateStatusTest {
  @Mock
  private BookingRepository bookings;

  @Mock
  private UserRepository users;

  @Mock
  private PetRepository pets;

  @Mock
  private ServiceCatalogRepository services;

  @Mock
  private BookingMapper mapper;

  @Mock
  private BookingHistoryService history;

  @Mock
  private NotificationService notifications;

  @Test
  void customerCannotCancelCompletedBooking() {
    BookingService service = service();
    Booking booking = booking(10L, BookingStatus.COMPLETED, 1L, 2L);
    when(bookings.findById(10L)).thenReturn(Optional.of(booking));

    BadRequestException ex = assertThrows(
        BadRequestException.class,
        () -> service.updateStatus(
            new CurrentUser(1L, "customer@example.com", Role.CUSTOMER),
            10L,
            new UpdateBookingStatusRequest(BookingStatus.CANCELLED)
        )
    );

    assertEquals("Booking is already completed or cancelled", ex.getMessage());
  }

  @Test
  void customerCannotProbeAnotherCustomersBookingBySendingSameStatus() {
    BookingService service = service();
    Booking booking = booking(11L, BookingStatus.CANCELLED, 2L, null);
    when(bookings.findById(11L)).thenReturn(Optional.of(booking));

    assertThrows(
        ForbiddenException.class,
        () -> service.updateStatus(
            new CurrentUser(1L, "customer@example.com", Role.CUSTOMER),
            11L,
            new UpdateBookingStatusRequest(BookingStatus.CANCELLED)
        )
    );
  }

  @Test
  void staffCanCompleteAssignedBooking() {
    BookingService service = service();
    Booking booking = booking(12L, BookingStatus.ASSIGNED, 1L, 2L);
    when(bookings.findById(12L)).thenReturn(Optional.of(booking));
    when(mapper.toResponse(any(Booking.class))).thenAnswer(invocation -> response(invocation.getArgument(0)));

    BookingResponse response = service.updateStatus(
        new CurrentUser(2L, "staff@example.com", Role.STAFF),
        12L,
        new UpdateBookingStatusRequest(BookingStatus.COMPLETED)
    );

    assertEquals(BookingStatus.COMPLETED, response.status());
    assertEquals(BookingStatus.COMPLETED, booking.getStatus());
  }

  @Test
  void staffCannotCompleteBookingAssignedToSomeoneElse() {
    BookingService service = service();
    Booking booking = booking(13L, BookingStatus.ASSIGNED, 1L, 3L);
    when(bookings.findById(13L)).thenReturn(Optional.of(booking));

    assertThrows(
        ForbiddenException.class,
        () -> service.updateStatus(
            new CurrentUser(2L, "staff@example.com", Role.STAFF),
            13L,
            new UpdateBookingStatusRequest(BookingStatus.COMPLETED)
        )
    );
  }

  @Test
  void adminCannotMoveBookingBackToPending() {
    BookingService service = service();
    Booking booking = booking(14L, BookingStatus.ASSIGNED, 1L, 2L);
    when(bookings.findById(14L)).thenReturn(Optional.of(booking));

    BadRequestException ex = assertThrows(
        BadRequestException.class,
        () -> service.updateStatus(
            new CurrentUser(1L, "admin@example.com", Role.ADMIN),
            14L,
            new UpdateBookingStatusRequest(BookingStatus.PENDING)
        )
    );

    assertEquals("Admins can only complete or cancel bookings", ex.getMessage());
  }

  private BookingService service() {
    return new BookingService(bookings, users, pets, services, mapper, history, notifications);
  }

  private Booking booking(Long id, BookingStatus status, Long customerId, Long staffId) {
    Booking booking = new Booking();
    booking.setId(id);
    booking.setStatus(status);
    booking.setCustomer(user(customerId));
    if (staffId != null) {
      booking.setAssignedStaff(user(staffId));
    }
    booking.setScheduledAt(OffsetDateTime.now().plusDays(1));
    booking.setAddress("123 Paw Street");
    booking.setPrice(new BigDecimal("45.00"));
    return booking;
  }

  private User user(Long id) {
    User user = new User();
    user.setId(id);
    return user;
  }

  private BookingResponse response(Booking booking) {
    return new BookingResponse(
        booking.getId(),
        null,
        null,
        null,
        null,
        booking.getScheduledAt(),
        booking.getScheduledEndAt(),
        booking.getDurationMinutes(),
        booking.getAddress(),
        booking.getNotes(),
        booking.getStatus(),
        booking.getPrice(),
        OffsetDateTime.now(),
        OffsetDateTime.now()
    );
  }
}
