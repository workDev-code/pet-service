package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.booking.BookingTestDataFactory.TestData;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BookingServiceCreateIT extends BookingIntegrationTestBase {
  @Autowired
  private BookingService bookingService;

  @Autowired
  private BookingTestDataFactory testDataFactory;

  @Test
  void createRejectsWhenServiceDurationExceedsWorkingHours() {
    TestData data = testDataFactory.create("duration-too-long");
    CurrentUser currentUser = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    OffsetDateTime scheduledAt = futureWorkingHour(3, 16);
    CreateBookingRequest request = new CreateBookingRequest(
        data.pet().getId(),
        data.service().getId(),
        scheduledAt.toString(),
        "123 Paw Street",
        "Should fail on duration"
    );

    BadRequestException thrown = assertThrows(BadRequestException.class, () -> bookingService.create(currentUser, request));

    assertEquals("Service must finish within working hours", thrown.getMessage());
    assertEquals(0, countActivePetSlot(data.pet().getId(), scheduledAt));
    assertEquals(0, countActiveServiceSlot(data.service().getId(), scheduledAt));
  }

  @Test
  void createSucceedsWhenServiceFitsExactlyWithinWorkingHours() {
    TestData data = testDataFactory.create("duration-boundary");
    CurrentUser currentUser = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    OffsetDateTime scheduledAt = futureWorkingHour(4, 15).withMinute(30);
    CreateBookingRequest request = new CreateBookingRequest(
        data.pet().getId(),
        data.service().getId(),
        scheduledAt.toString(),
        "123 Paw Street",
        "Should fit exactly"
    );

    BookingResponse response = bookingService.create(currentUser, request);

    assertEquals(BookingStatus.PENDING, response.status());
    assertEquals(data.service().getPrice(), response.price());
    assertEquals(1, countActivePetSlot(data.pet().getId(), scheduledAt));
    assertEquals(1, countActiveServiceSlot(data.service().getId(), scheduledAt));
  }

  @Test
  void createRejectsDuplicateServiceSlotAndLeavesExactlyOneActiveBooking() {
    assertUniquePetSlotIndexExists();
    TestData data = testDataFactory.create("duplicate-service");
    User sameCustomer = data.customer();
    CurrentUser currentUser = new CurrentUser(sameCustomer.getId(), sameCustomer.getEmail(), Role.CUSTOMER);
    var secondPet = testDataFactory.createSiblingPet(sameCustomer, "second-pet");
    OffsetDateTime scheduledAt = futureWorkingHour(5, 15).withMinute(30);

    BookingResponse first = bookingService.create(
        currentUser,
        new CreateBookingRequest(
            data.pet().getId(),
            data.service().getId(),
            scheduledAt.toString(),
            "123 Paw Street",
            "First service slot"
        )
    );

    RuntimeException thrown = assertThrows(
        RuntimeException.class,
        () -> bookingService.create(
            currentUser,
            new CreateBookingRequest(
                secondPet.getId(),
                data.service().getId(),
                scheduledAt.toString(),
                "123 Paw Street",
                "Second service slot"
            )
        )
    );

    assertEquals(BookingStatus.PENDING, first.status());
    assertInstanceOf(DuplicateServiceSlotException.class, thrown);
    assertEquals(1, countActiveServiceSlot(data.service().getId(), scheduledAt));
    assertEquals(1, countActivePetSlot(data.pet().getId(), scheduledAt));
    assertEquals(0, countActivePetSlot(secondPet.getId(), scheduledAt));
  }
}
