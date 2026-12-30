package com.example.petservice.notification;

import java.time.OffsetDateTime;
import java.util.List;

public final class NotificationDtos {
  private NotificationDtos() {}

  public record NotificationResponse(
      Long id,
      Long bookingId,
      NotificationType type,
      String actorName,
      String petName,
      boolean read,
      OffsetDateTime createdAt
  ) {}

  public record NotificationInboxResponse(
      List<NotificationResponse> items,
      long unreadCount
  ) {}
}
