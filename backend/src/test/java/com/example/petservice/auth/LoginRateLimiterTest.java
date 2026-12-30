package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.petservice.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {
  @Test
  void blocksAfterMaxAttemptsAndResetsAfterSuccess() {
    MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    LoginRateLimiter limiter = new LoginRateLimiter(5, Duration.ofMinutes(15), clock);

    for (int attempt = 0; attempt < 5; attempt++) {
      limiter.checkAllowed("203.0.113.5", "user@example.com");
      limiter.recordFailure("203.0.113.5", "user@example.com");
    }

    assertThrows(
        TooManyRequestsException.class,
        () -> limiter.checkAllowed("203.0.113.5", "user@example.com")
    );

    limiter.reset("203.0.113.5", "user@example.com");
    assertDoesNotThrow(() -> limiter.checkAllowed("203.0.113.5", "user@example.com"));
  }

  @Test
  void allowsAgainAfterWindowExpires() {
    MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    LoginRateLimiter limiter = new LoginRateLimiter(5, Duration.ofMinutes(15), clock);

    for (int attempt = 0; attempt < 5; attempt++) {
      limiter.recordFailure("203.0.113.5", "user@example.com");
    }
    assertThrows(
        TooManyRequestsException.class,
        () -> limiter.checkAllowed("203.0.113.5", "user@example.com")
    );

    clock.advance(Duration.ofMinutes(15).plusSeconds(1));
    assertDoesNotThrow(() -> limiter.checkAllowed("203.0.113.5", "user@example.com"));
  }

  @Test
  void limitsAttemptsAcrossEmailsFromSameIp() {
    MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    LoginRateLimiter limiter = new LoginRateLimiter(5, Duration.ofMinutes(15), clock);

    for (int attempt = 0; attempt < 20; attempt++) {
      limiter.recordFailure("203.0.113.5", "user" + attempt + "@example.com");
    }

    assertThrows(
        TooManyRequestsException.class,
        () -> limiter.checkAllowed("203.0.113.5", "another@example.com")
    );
  }

  private static final class MutableClock extends Clock {
    private Instant instant;

    private MutableClock(Instant instant) {
      this.instant = instant;
    }

    void advance(Duration duration) {
      instant = instant.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }
}
