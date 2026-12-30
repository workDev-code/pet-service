package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.availability.AvailabilityService;
import com.example.petservice.availability.AvailabilityDtos.AvailabilityResponse;
import com.example.petservice.availability.AvailabilityDtos.SlotUnavailableReason;
import com.example.petservice.booking.BookingDtos.AssignBookingRequest;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.booking.BookingTestDataFactory.TestData;
import com.example.petservice.notification.NotificationRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class BookingMvpFlowIT extends BookingIntegrationTestBase {
  private static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  @Autowired private BookingService bookingService;
  @Autowired private BookingHistoryService historyService;
  @Autowired private AvailabilityService availabilityService;
  @Autowired private BookingTestDataFactory testDataFactory;
  @Autowired private NotificationRepository notifications;
  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void bookingJourneyTracksHistoryNotificationsAndAvailability() {
    String label = uniqueLabel();
    User admin = testDataFactory.createAdmin(label);
    TestData data = testDataFactory.create(label);
    User staff = testDataFactory.createStaff(label);
    CurrentUser customer = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    OffsetDateTime start = futureWorkingHour(7, 10);

    BookingResponse created = bookingService.create(customer, new CreateBookingRequest(
        data.pet().getId(), data.service().getId(), start.toString(), "123 Paw Street", "First visit"
    ));

    assertEquals(BookingStatus.PENDING, created.status());
    assertTrue(historyService.list(created.id()).stream().anyMatch(event -> event.type() == BookingEventType.CREATED));
    assertEquals(1, notifications.countByUserIdAndReadAtIsNull(data.customer().getId()));
    assertEquals(1, notifications.countByUserIdAndReadAtIsNull(admin.getId()));

    AvailabilityResponse availability = availabilityService.get(
        customer,
        start.atZoneSameInstant(SHOP_ZONE).toLocalDate(),
        data.service().getId(),
        data.pet().getId(),
        null
    );
    assertTrue(availability.slots().stream().anyMatch(slot ->
        slot.startAt().equals(start) && !slot.available() && slot.reason() == SlotUnavailableReason.PET_BUSY));

    CurrentUser adminUser = new CurrentUser(admin.getId(), admin.getEmail(), Role.ADMIN);
    BookingResponse assigned = bookingService.assign(adminUser, created.id(), new AssignBookingRequest(staff.getId()));

    assertEquals(BookingStatus.ASSIGNED, assigned.status());
    List<BookingHistoryDtos.BookingHistoryResponse> history = historyService.list(created.id());
    assertEquals(List.of(BookingEventType.CREATED, BookingEventType.ASSIGNED),
        history.stream().map(BookingHistoryDtos.BookingHistoryResponse::type).toList());
    assertEquals(1, notifications.countByUserIdAndReadAtIsNull(staff.getId()));
  }

  @Test
  void rejectsOverlappingPetAndStaffIntervalsAtDifferentStartTimes() {
    String label = uniqueLabel();
    TestData first = testDataFactory.create(label + "-first");
    TestData second = testDataFactory.create(label + "-second");
    var secondPet = testDataFactory.createSiblingPet(first.customer(), "sibling-" + label);
    User staff = testDataFactory.createStaff(label);
    CurrentUser customer = new CurrentUser(first.customer().getId(), first.customer().getEmail(), Role.CUSTOMER);
    CurrentUser admin = new CurrentUser(999999L, "admin@example.com", Role.ADMIN);
    OffsetDateTime firstStart = futureWorkingHour(8, 10);
    OffsetDateTime overlappingStart = firstStart.plusMinutes(30);

    BookingResponse firstBooking = bookingService.create(customer, new CreateBookingRequest(
        first.pet().getId(), first.service().getId(), firstStart.toString(), "123 Paw Street", null
    ));

    DuplicatePetBookingException petConflict = assertThrows(
        DuplicatePetBookingException.class,
        () -> bookingService.create(customer, new CreateBookingRequest(
            first.pet().getId(),
            second.service().getId(),
            overlappingStart.toString(),
            "123 Paw Street",
            null
        ))
    );
    assertEquals("DUPLICATE_PET_SLOT", petConflict.getCode());

    BookingResponse secondBooking = bookingService.create(customer, new CreateBookingRequest(
        secondPet.getId(), second.service().getId(), overlappingStart.toString(), "123 Paw Street", null
    ));
    bookingService.assign(admin, firstBooking.id(), new AssignBookingRequest(staff.getId()));

    DuplicateStaffSlotException staffConflict = assertThrows(
        DuplicateStaffSlotException.class,
        () -> bookingService.assign(admin, secondBooking.id(), new AssignBookingRequest(staff.getId()))
    );
    assertEquals("DUPLICATE_STAFF_SLOT", staffConflict.getCode());
  }

  @Test
  void databasePreventsConcurrentOverlappingStartsForSamePet() throws Exception {
    String label = uniqueLabel();
    TestData data = testDataFactory.create(label);
    var secondService = testDataFactory.createService(label + "-other", 90);
    CurrentUser customer = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    OffsetDateTime start = futureWorkingHour(9, 13);

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch go = new CountDownLatch(1);
    Callable<Object> createFirst = () -> createRace(customer, data.pet().getId(), data.service().getId(), start, ready, go);
    Callable<Object> createSecond = () -> createRace(
        customer, data.pet().getId(), secondService.getId(), start.plusMinutes(30), ready, go
    );

    Future<Object> first = executor.submit(createFirst);
    Future<Object> second = executor.submit(createSecond);
    assertTrue(ready.await(5, TimeUnit.SECONDS));
    go.countDown();
    List<Object> results = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
    executor.shutdown();
    assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

    assertEquals(1, results.stream().filter(BookingResponse.class::isInstance).count());
    Object failure = results.stream().filter(result -> result instanceof RuntimeException).findFirst().orElseThrow();
    assertInstanceOf(DuplicatePetBookingException.class, failure);
    assertEquals("ex_bookings_pet_time", jdbcTemplate.queryForObject(
        "select conname from pg_constraint where conname = 'ex_bookings_pet_time'",
        String.class
    ));
  }

  private Object createRace(
      CurrentUser customer,
      Long petId,
      Long serviceId,
      OffsetDateTime start,
      CountDownLatch ready,
      CountDownLatch go
  ) throws InterruptedException {
    ready.countDown();
    assertTrue(go.await(5, TimeUnit.SECONDS));
    try {
      return bookingService.create(customer, new CreateBookingRequest(
          petId, serviceId, start.toString(), "123 Paw Street", null
      ));
    } catch (RuntimeException ex) {
      return ex;
    }
  }

  private static String uniqueLabel() {
    return UUID.randomUUID().toString().substring(0, 8);
  }
}
