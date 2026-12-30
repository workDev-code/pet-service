package com.example.petservice.booking;

import com.example.petservice.common.BadRequestException;
import java.util.Locale;

/** Sort options supported by the paginated booking list. */
public enum BookingSort {
  NEWEST,
  STATUS;

  public static BookingSort from(String value) {
    if (value == null || value.isBlank()) {
      return NEWEST;
    }
    return switch (value.trim().toLowerCase(Locale.ROOT)) {
      case "newest" -> NEWEST;
      case "status" -> STATUS;
      default -> throw new BadRequestException("Unsupported booking sort: " + value);
    };
  }
}
