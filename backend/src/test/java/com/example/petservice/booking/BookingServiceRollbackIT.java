package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.petservice.booking.BookingTestDataFactory.TestData;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BookingServiceRollbackIT extends BookingIntegrationTestBase {
  @Autowired
  private BookingTestDataFactory testDataFactory;

  @Autowired
  private RollbackProbe rollbackProbe;

  @Test
  void saveAndFlushRollsBackWhenRuntimeExceptionHappensBeforeCommit() {
    assertUniquePetSlotIndexExists();
    TestData data = testDataFactory.create("rollback");
    OffsetDateTime scheduledAt = futureWorkingHour(3, 10);

    RuntimeException thrown = assertThrows(
        RuntimeException.class,
        () -> rollbackProbe.saveAndFlushThenFail(data.customer(), data.pet(), data.service(), scheduledAt)
    );

    assertEquals("boom after saveAndFlush", thrown.getMessage());
    assertEquals(0, countActivePetSlot(data.pet().getId(), scheduledAt));
  }
}
