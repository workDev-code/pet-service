package com.example.petservice.booking;

import jakarta.annotation.PreDestroy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Mở một connection PostgreSQL riêng (không mượn từ Hikari pool) để chạy LISTEN bookings_changed.
 * Mỗi notification nhận được sẽ được chuyển cho {@link BookingEventStream} để đẩy qua SSE.
 * Nếu mất kết nối DB, tự động kết nối lại sau vài giây.
 */
@Component
public class BookingNotifyListener {
  static final String CHANNEL = "bookings_changed";
  private static final Logger log = LoggerFactory.getLogger(BookingNotifyListener.class);
  private static final long RECONNECT_DELAY_MILLIS = 5_000;
  private static final int POLL_TIMEOUT_MILLIS = 5_000;

  private final String url;
  private final String username;
  private final String password;
  private final BookingEventStream eventStream;

  private volatile boolean running;
  private volatile Connection connection;
  private Thread thread;

  public BookingNotifyListener(DataSourceProperties dataSourceProperties, BookingEventStream eventStream) {
    this.url = dataSourceProperties.getUrl();
    this.username = dataSourceProperties.getUsername();
    this.password = dataSourceProperties.getPassword();
    this.eventStream = eventStream;
  }

  @EventListener(ApplicationReadyEvent.class)
  public synchronized void start() {
    if (running) {
      return;
    }
    running = true;
    thread = new Thread(this::listenLoop, "booking-notify-listener");
    thread.setDaemon(true);
    thread.start();
  }

  @PreDestroy
  public synchronized void stop() {
    running = false;
    closeConnectionQuietly();
    if (thread != null) {
      thread.interrupt();
    }
  }

  private void listenLoop() {
    while (running) {
      try (Connection conn = DriverManager.getConnection(url, username, password)) {
        connection = conn;
        try (Statement statement = conn.createStatement()) {
          statement.execute("LISTEN " + CHANNEL);
        }
        log.info("PostgreSQL LISTEN '{}' started", CHANNEL);

        PGConnection pgConnection = conn.unwrap(PGConnection.class);
        while (running) {
          PGNotification[] notifications = pgConnection.getNotifications(POLL_TIMEOUT_MILLIS);
          if (notifications == null) {
            continue;
          }
          for (PGNotification notification : notifications) {
            eventStream.publishBookingChanged(notification.getParameter());
          }
        }
      } catch (SQLException ex) {
        if (running) {
          log.warn("PostgreSQL LISTEN '{}' lost connection ({}); reconnecting in {} ms",
              CHANNEL, ex.getMessage(), RECONNECT_DELAY_MILLIS);
        }
      } finally {
        connection = null;
      }

      if (!running) {
        return;
      }
      try {
        Thread.sleep(RECONNECT_DELAY_MILLIS);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        return;
      }
    }
  }

  private void closeConnectionQuietly() {
    Connection conn = connection;
    if (conn != null) {
      try {
        conn.close();
      } catch (SQLException ignored) {
        // bỏ qua khi đang shutdown
      }
    }
  }
}
