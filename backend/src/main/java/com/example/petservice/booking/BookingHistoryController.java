package com.example.petservice.booking;

import com.example.petservice.auth.AuthUserDetails;
import com.example.petservice.booking.BookingHistoryDtos.BookingHistoryResponse;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
public class BookingHistoryController {
  private final BookingService bookingService;
  private final BookingHistoryService historyService;

  public BookingHistoryController(BookingService bookingService, BookingHistoryService historyService) {
    this.bookingService = bookingService;
    this.historyService = historyService;
  }

  @GetMapping("/{id}/history")
  List<BookingHistoryResponse> history(
      @AuthenticationPrincipal AuthUserDetails user,
      @PathVariable Long id
  ) {
    bookingService.get(user.currentUser(), id);
    return historyService.list(id);
  }
}
