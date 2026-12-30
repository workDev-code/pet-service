package com.example.petservice.availability;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class AvailabilityDtos {
  private AvailabilityDtos() {}

  public enum SlotUnavailableReason {
    PAST,
    PET_BUSY,
    SERVICE_BUSY,
    STAFF_BUSY
  }

  public record AvailabilitySlot(
      OffsetDateTime startAt,
      OffsetDateTime endAt,
      boolean available,
      SlotUnavailableReason reason
  ) {}

  public record AvailabilityResponse(
      LocalDate date,
      String zone,
      Long serviceId,
      int durationMinutes,
      List<AvailabilitySlot> slots
  ) {}
}
