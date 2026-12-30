package com.example.petservice.booking;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class BookingNotifyListenerIntegrationTest {
  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void postgresProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    registry.add("spring.flyway.enabled", () -> "true");
  }

  @MockBean
  BookingEventStream eventStream;

  @Autowired
  BookingTestDataFactory testDataFactory;

  @Autowired
  JdbcTemplate jdbcTemplate;

  @Test
  void publishesNotificationForInsertUpdateAndDelete() {
    BookingTestDataFactory.TestData data = testDataFactory.create("notify");
    OffsetDateTime scheduledAt = OffsetDateTime.now(ZoneOffset.UTC)
        .plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
    Long id = jdbcTemplate.queryForObject("""
        insert into bookings (
          customer_id, pet_id, service_id, scheduled_at, scheduled_end_at, duration_minutes, address, status, price
        )
        values (?, ?, ?, ?, ?, ?, '123 Test Street', 'PENDING', 75.00)
        returning id
        """, Long.class, data.customer().getId(), data.pet().getId(), data.service().getId(), scheduledAt,
        scheduledAt.plusMinutes(data.service().getDurationMinutes()), data.service().getDurationMinutes());

    awaitNotification(id, "INSERT");

    jdbcTemplate.update("update bookings set status = 'ASSIGNED', updated_at = now() where id = ?", id);
    awaitNotification(id, "UPDATE");

    jdbcTemplate.update("delete from bookings where id = ?", id);
    awaitNotification(id, "DELETE");
  }

  private void awaitNotification(long id, String op) {
    verify(eventStream, timeout(5000).atLeastOnce()).publishBookingChanged(argThat(payload ->
        payload != null
            && payload.contains("\"id\": " + id)
            && payload.contains("\"op\": \"" + op + "\"")));
  }
}
