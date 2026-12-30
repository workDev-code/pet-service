package com.example.petservice.booking;

import java.time.OffsetDateTime;

public final class BookingHistoryDtos {
  private BookingHistoryDtos() {}

  public record BookingHistoryResponse(
      Long id,
      BookingEventType type,
      BookingStatus fromStatus,
      BookingStatus toStatus,
      Long actorUserId,
      String actorName,
      String actorRole,
      Long staffUserId,
      String staffName,
      OffsetDateTime createdAt
  ) {}
}
