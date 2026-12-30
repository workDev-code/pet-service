package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
abstract class BookingIntegrationTestBase {
  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @Autowired
  private BookingRepository bookings;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @DynamicPropertySource
  static void postgresProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    registry.add("spring.flyway.enabled", () -> "true");
  }

  protected void assertUniquePetSlotIndexExists() {
    String indexName = jdbcTemplate.queryForObject(
        "select to_regclass('public.ux_bookings_pet_scheduled_active')::text",
        String.class
    );
    assertEquals("ux_bookings_pet_scheduled_active", indexName);
  }

  protected long countActivePetSlot(Long petId, OffsetDateTime scheduledAt) {
    return bookings.countByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        petId,
        scheduledAt,
        BookingStatus.CANCELLED
    );
  }

  protected long countActiveServiceSlot(Long serviceId, OffsetDateTime scheduledAt) {
    return bookings.countByServiceIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        serviceId,
        scheduledAt,
        BookingStatus.CANCELLED
    );
  }

  protected OffsetDateTime futureWorkingHour(int plusDays, int hour) {
    return OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        .plusDays(plusDays)
        .withHour(hour)
        .withMinute(0)
        .withSecond(0)
        .withNano(0);
  }
}
