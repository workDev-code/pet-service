package com.example.petservice.booking;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Giữ danh sách các SSE client đang kết nối tới /api/bookings/stream
 * và broadcast tín hiệu "booking thay đổi" (từ PostgreSQL NOTIFY) cho tất cả client.
 */
@Component
public class BookingEventStream {
  private static final Logger log = LoggerFactory.getLogger(BookingEventStream.class);
  private static final long HEARTBEAT_INTERVAL_SECONDS = 20;

  private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
  private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
    Thread thread = new Thread(runnable, "booking-sse-heartbeat");
    thread.setDaemon(true);
    return thread;
  });

  public BookingEventStream() {
    heartbeatScheduler.scheduleAtFixedRate(
        this::sendHeartbeat,
        HEARTBEAT_INTERVAL_SECONDS,
        HEARTBEAT_INTERVAL_SECONDS,
        TimeUnit.SECONDS
    );
  }

  public SseEmitter subscribe() {
    // 0L = không timeout; kết nối sống tới khi client đóng hoặc server tắt.
    SseEmitter emitter = new SseEmitter(0L);
    emitters.add(emitter);
    emitter.onCompletion(() -> emitters.remove(emitter));
    emitter.onTimeout(() -> emitters.remove(emitter));
    emitter.onError(error -> emitters.remove(emitter));

    // Gửi 1 event ngay khi kết nối để response headers được flush xuống browser.
    try {
      emitter.send(SseEmitter.event().name("connected").data("ok"));
    } catch (IOException | IllegalStateException ex) {
      emitters.remove(emitter);
    }
    return emitter;
  }

  public void publishBookingChanged(String payload) {
    for (SseEmitter emitter : emitters) {
      try {
        emitter.send(SseEmitter.event().name("booking-changed").data(payload));
      } catch (IOException | IllegalStateException ex) {
        log.debug("Removing SSE emitter after send failure: {}", ex.getMessage());
        emitters.remove(emitter);
      }
    }
  }

  private void sendHeartbeat() {
    for (SseEmitter emitter : emitters) {
      try {
        // Comment ": ping" giữ kết nối qua proxy/load balancer mà không tạo event cho client.
        emitter.send(SseEmitter.event().comment("ping"));
      } catch (IOException | IllegalStateException ex) {
        emitters.remove(emitter);
      }
    }
  }

  @PreDestroy
  void shutdown() {
    heartbeatScheduler.shutdownNow();
    for (SseEmitter emitter : emitters) {
      emitter.complete();
    }
    emitters.clear();
  }
}
