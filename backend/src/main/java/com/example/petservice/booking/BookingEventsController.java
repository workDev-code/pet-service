package com.example.petservice.booking;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/bookings")
public class BookingEventsController {
  private final BookingEventStream eventStream;

  public BookingEventsController(BookingEventStream eventStream) {
    this.eventStream = eventStream;
  }

  @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  SseEmitter stream(HttpServletResponse response) {
    response.setHeader("X-Accel-Buffering", "no");
    return eventStream.subscribe();
  }
}
