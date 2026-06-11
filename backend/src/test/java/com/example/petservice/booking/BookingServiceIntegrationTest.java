package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.common.BusinessException;
import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class BookingServiceIntegrationTest {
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

  @Autowired
  private BookingService bookingService;

  @Autowired
  private BookingRepository bookings;

  @Autowired
  private UserRepository users;

  @Autowired
  private PetRepository pets;

  @Autowired
  private ServiceCatalogRepository services;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private RollbackProbe rollbackProbe;

  @Test
  void saveAndFlushRollsBackWhenRuntimeExceptionHappensBeforeCommit() {
    assertUniquePetSlotIndexExists();
    TestData data = createTestData("rollback");
    OffsetDateTime scheduledAt = futureWorkingHour(3, 10);

    RuntimeException thrown = assertThrows(
        RuntimeException.class,
        () -> rollbackProbe.saveAndFlushThenFail(data.customer(), data.pet(), data.service(), scheduledAt)
    );

    assertEquals("boom after saveAndFlush", thrown.getMessage());
    assertEquals(0, countActivePetSlot(data.pet().getId(), scheduledAt));
  }

  @Test
  void concurrentCreateWithSamePetAndScheduledAtLeavesExactlyOneActiveBooking() throws Exception {
    assertUniquePetSlotIndexExists();
    TestData data = createTestData("concurrent");
    CurrentUser currentUser = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    OffsetDateTime scheduledAt = futureWorkingHour(5, 11);
    CreateBookingRequest request = new CreateBookingRequest(
        data.pet().getId(),
        data.service().getId(),
        scheduledAt.toString(),
        "123 Paw Street",
        "Concurrency probe"
    );

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch start = new CountDownLatch(1);
    Callable<Object> create = () -> {
      ready.countDown();
      assertTrue(start.await(5, TimeUnit.SECONDS));
      try {
        return bookingService.create(currentUser, request);
      } catch (RuntimeException ex) {
        return ex;
      }
    };

    Future<Object> first = executor.submit(create);
    Future<Object> second = executor.submit(create);
    assertTrue(ready.await(5, TimeUnit.SECONDS));
    start.countDown();

    List<Object> results = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
    executor.shutdown();
    assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

    long successes = results.stream()
        .filter(BookingDtos.BookingResponse.class::isInstance)
        .count();
    List<BusinessException> businessFailures = results.stream()
        .filter(BusinessException.class::isInstance)
        .map(BusinessException.class::cast)
        .toList();

    assertEquals(1, successes);
    assertEquals(1, businessFailures.size());
    BusinessException failure = businessFailures.getFirst();
    assertInstanceOf(DuplicatePetBookingException.class, failure);
    assertEquals("DUPLICATE_PET_SLOT", failure.getCode());
    assertEquals(1, countActivePetSlot(data.pet().getId(), scheduledAt));
  }

  private void assertUniquePetSlotIndexExists() {
    String indexName = jdbcTemplate.queryForObject(
        "select to_regclass('public.ux_bookings_pet_scheduled_active')::text",
        String.class
    );
    assertEquals("ux_bookings_pet_scheduled_active", indexName);
  }

  private long countActivePetSlot(Long petId, OffsetDateTime scheduledAt) {
    return bookings.countByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        petId,
        scheduledAt,
        BookingStatus.CANCELLED
    );
  }

  private TestData createTestData(String label) {
    String suffix = label + "-" + UUID.randomUUID();

    User customer = new User();
    customer.setFullName("Integration Customer");
    customer.setEmail("customer-" + suffix + "@example.com");
    customer.setPasswordHash("{noop}Password123!");
    customer.setRole(Role.CUSTOMER);
    customer = users.saveAndFlush(customer);

    Pet pet = new Pet();
    pet.setOwner(customer);
    pet.setName("Mochi " + suffix.substring(0, 8));
    pet.setSpecies("Dog");
    pet.setBreed("Poodle");
    pet.setWeightKg(new BigDecimal("7.50"));
    pet = pets.saveAndFlush(pet);

    ServiceCatalog service = new ServiceCatalog();
    service.setName("Full Grooming " + suffix.substring(0, 8));
    service.setDescription("Integration test service");
    service.setPrice(new BigDecimal("75.00"));
    service.setDurationMinutes(90);
    service.setActive(true);
    service = services.saveAndFlush(service);

    return new TestData(customer, pet, service);
  }

  private OffsetDateTime futureWorkingHour(int plusDays, int hour) {
    return OffsetDateTime.now(ZoneOffset.UTC)
        .plusDays(plusDays)
        .withHour(hour)
        .withMinute(0)
        .withSecond(0)
        .withNano(0);
  }

  private record TestData(User customer, Pet pet, ServiceCatalog service) {}

  @TestConfiguration
  static class RollbackProbeConfig {
    @Bean
    RollbackProbe rollbackProbe(BookingRepository bookings) {
      return new RollbackProbe(bookings);
    }
  }

  static class RollbackProbe {
    private final BookingRepository bookings;

    RollbackProbe(BookingRepository bookings) {
      this.bookings = bookings;
    }

    @Transactional
    void saveAndFlushThenFail(
        User customer,
        Pet pet,
        ServiceCatalog service,
        OffsetDateTime scheduledAt
    ) {
      Booking booking = new Booking();
      booking.setCustomer(customer);
      booking.setPet(pet);
      booking.setService(service);
      booking.setScheduledAt(scheduledAt);
      booking.setAddress("123 Paw Street");
      booking.setNotes("Rollback probe");
      booking.setStatus(BookingStatus.PENDING);
      booking.setPrice(service.getPrice());
      booking.setDeletedAt(null);

      bookings.saveAndFlush(booking);
      throw new RuntimeException("boom after saveAndFlush");
    }
  }
}
