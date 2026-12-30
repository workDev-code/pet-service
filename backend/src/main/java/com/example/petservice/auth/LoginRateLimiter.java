package com.example.petservice.auth;

import com.example.petservice.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LoginRateLimiter {
  private static final int IP_ATTEMPT_MULTIPLIER = 4;
  private static final int CLEANUP_THRESHOLD = 10_000;

  private final int maxAttempts;
  private final Duration window;
  private final Clock clock;
  private final ConcurrentHashMap<String, AttemptWindow> windows = new ConcurrentHashMap<>();

  @Autowired
  public LoginRateLimiter(
      @Value("${app.security.login-rate-limit.max-attempts:5}") int maxAttempts,
      @Value("${app.security.login-rate-limit.window-minutes:15}") long windowMinutes
  ) {
    this(maxAttempts, Duration.ofMinutes(windowMinutes), Clock.systemUTC());
  }

  LoginRateLimiter(int maxAttempts, Duration window, Clock clock) {
    this.maxAttempts = maxAttempts;
    this.window = window;
    this.clock = clock;
  }

  public void checkAllowed(String clientIp, String email) {
    Instant now = clock.instant();
    cleanupIfNeeded(now);
    checkBucket(pairKey(clientIp, email), maxAttempts, now);
    checkBucket(ipKey(clientIp), maxAttempts * IP_ATTEMPT_MULTIPLIER, now);
  }

  public void recordFailure(String clientIp, String email) {
    Instant now = clock.instant();
    cleanupIfNeeded(now);
    recordBucket(pairKey(clientIp, email), now);
    recordBucket(ipKey(clientIp), now);
  }

  public void reset(String clientIp, String email) {
    windows.remove(pairKey(clientIp, email));
  }

  private void checkBucket(String key, int limit, Instant now) {
    AttemptWindow current = windows.get(key);
    if (current == null) {
      return;
    }
    if (current.isExpired(now, window)) {
      windows.remove(key, current);
      return;
    }
    if (current.failures() >= limit) {
      throw new TooManyRequestsException("Too many login attempts. Please try again later.");
    }
  }

  private void recordBucket(String key, Instant now) {
    windows.compute(key, (ignored, current) -> {
      if (current == null || current.isExpired(now, window)) {
        return new AttemptWindow(now, 1);
      }
      return new AttemptWindow(current.windowStart(), current.failures() + 1);
    });
  }

  private void cleanupIfNeeded(Instant now) {
    if (windows.size() < CLEANUP_THRESHOLD) {
      return;
    }
    windows.entrySet().removeIf(entry -> entry.getValue().isExpired(now, window));
  }

  private String pairKey(String clientIp, String email) {
    String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    return "pair:" + normalizeIp(clientIp) + "|" + normalizedEmail;
  }

  private String ipKey(String clientIp) {
    return "ip:" + normalizeIp(clientIp);
  }

  private String normalizeIp(String clientIp) {
    return clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
  }

  private record AttemptWindow(Instant windowStart, int failures) {
    boolean isExpired(Instant now, Duration window) {
      return !now.isBefore(windowStart.plus(window));
    }
  }
}
