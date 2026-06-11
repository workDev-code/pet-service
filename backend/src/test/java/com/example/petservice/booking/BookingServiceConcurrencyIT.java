package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.booking.BookingTestDataFactory.TestData;
import com.example.petservice.common.BusinessException;
import com.example.petservice.user.Role;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BookingServiceConcurrencyIT extends BookingIntegrationTestBase {
  @Autowired
  private BookingService bookingService;

  @Autowired
  private BookingTestDataFactory testDataFactory;

  @Test
  void concurrentCreateWithSamePetAndScheduledAtLeavesExactlyOneActiveBooking() throws Exception {
    assertUniquePetSlotIndexExists();
    TestData data = testDataFactory.create("concurrent");
    CurrentUser currentUser = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    OffsetDateTime scheduledAt = futureWorkingHour(5, 11);
    CreateBookingRequest request = new CreateBookingRequest(
        data.pet().getId(),
        data.service().getId(),
        scheduledAt.toString(),
        "123 Paw Street",
        "Concurrency probe"
    );

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch start = new CountDownLatch(1);
    Callable<Object> create = () -> {
      ready.countDown();
      assertTrue(start.await(5, TimeUnit.SECONDS));
      try {
        return bookingService.create(currentUser, request);
      } catch (RuntimeException ex) {
        return ex;
      }
    };

    Future<Object> first = executor.submit(create);
    Future<Object> second = executor.submit(create);
    assertTrue(ready.await(5, TimeUnit.SECONDS));
    start.countDown();

    List<Object> results = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
    executor.shutdown();
    assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

    long successes = results.stream()
        .filter(BookingDtos.BookingResponse.class::isInstance)
        .count();
    List<BusinessException> businessFailures = results.stream()
        .filter(BusinessException.class::isInstance)
        .map(BusinessException.class::cast)
        .toList();

    assertEquals(1, successes);
    assertEquals(1, businessFailures.size());
    BusinessException failure = businessFailures.getFirst();
    assertInstanceOf(DuplicatePetBookingException.class, failure);
    assertEquals("DUPLICATE_PET_SLOT", failure.getCode());
    assertEquals(1, countActivePetSlot(data.pet().getId(), scheduledAt));
  }
}
