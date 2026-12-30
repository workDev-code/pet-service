package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.AssignBookingRequest;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.BookingStatsResponse;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.common.BusinessException;
import com.example.petservice.common.PageResponse;
import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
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
  private BookingQueryService bookingQueryService;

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
    // Both constraints apply to an identical request. PostgreSQL may report the
    // pet or service exclusion constraint first, depending on which insert wins.
    assertTrue(failure instanceof DuplicatePetBookingException
        || failure instanceof DuplicateServiceSlotException);
    assertTrue(failure.getCode().equals("DUPLICATE_PET_SLOT")
        || failure.getCode().equals("DUPLICATE_SERVICE_SLOT"));
    assertEquals(1, countActivePetSlot(data.pet().getId(), scheduledAt));
  }

  @Test
  void listPaginatesNewestCreatedBookingFirst() {
    TestData data = createTestData("order");
    CurrentUser customer = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);

    // Created first, but scheduled later.
    BookingResponse older = createBooking(data, customer, 6, 8);
    BookingResponse middle = createBooking(data, customer, 4, 10);
    // Created last, but scheduled earlier: it must still be listed first.
    BookingResponse newer = createBooking(data, customer, 2, 12);

    PageResponse<BookingResponse> firstPage =
        bookingQueryService.list(customer, null, BookingSort.NEWEST, 0, 2);

    assertEquals(3, firstPage.totalElements());
    assertEquals(2, firstPage.totalPages());
    assertEquals(0, firstPage.page());
    assertEquals(2, firstPage.size());
    assertEquals(List.of(newer.id(), middle.id()), ids(firstPage));

    PageResponse<BookingResponse> secondPage =
        bookingQueryService.list(customer, null, BookingSort.NEWEST, 1, 2);

    assertEquals(3, secondPage.totalElements());
    assertEquals(List.of(older.id()), ids(secondPage));

    PageResponse<BookingResponse> outOfRange =
        bookingQueryService.list(customer, null, BookingSort.NEWEST, 5, 2);

    assertTrue(outOfRange.content().isEmpty());
    assertEquals(3, outOfRange.totalElements());
  }

  @Test
  void listFiltersByStatusAndSortsByStatusRank() {
    TestData data = createTestData("status");
    CurrentUser customer = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    User admin = users.saveAndFlush(adminUser());
    CurrentUser adminUser = new CurrentUser(admin.getId(), admin.getEmail(), Role.ADMIN);

    BookingResponse pending = createBooking(data, customer, 2, 8);
    BookingResponse assigned = createBooking(data, customer, 2, 10);
    BookingResponse completed = createBooking(data, customer, 2, 12);
    BookingResponse cancelled = createBooking(data, customer, 2, 14);

    User staff = users.saveAndFlush(staffUser());
    bookingService.assign(adminUser, assigned.id(), new AssignBookingRequest(staff.getId()));
    setStatus(completed.id(), BookingStatus.COMPLETED);
    setStatus(cancelled.id(), BookingStatus.CANCELLED);

    PageResponse<BookingResponse> byStatus =
        bookingQueryService.list(customer, null, BookingSort.STATUS, 0, 10);

    assertEquals(
        List.of(pending.id(), assigned.id(), completed.id(), cancelled.id()),
        ids(byStatus)
    );

    PageResponse<BookingResponse> onlyAssigned =
        bookingQueryService.list(customer, BookingStatus.ASSIGNED, BookingSort.NEWEST, 0, 10);

    assertEquals(1, onlyAssigned.totalElements());
    assertEquals(List.of(assigned.id()), ids(onlyAssigned));

    BookingStatsResponse stats = bookingQueryService.stats(customer);
    assertEquals(4, stats.total());
    assertEquals(1, stats.pending());
    assertEquals(1, stats.assigned());
    assertEquals(1, stats.completed());
    assertEquals(1, stats.cancelled());
  }

  @Test
  void listAndStatsAreScopedByRole() {
    TestData data = createTestData("scope");
    CurrentUser customer = new CurrentUser(data.customer().getId(), data.customer().getEmail(), Role.CUSTOMER);
    User admin = users.saveAndFlush(adminUser());
    User staff = users.saveAndFlush(staffUser());
    CurrentUser adminUser = new CurrentUser(admin.getId(), admin.getEmail(), Role.ADMIN);
    CurrentUser staffUser = new CurrentUser(staff.getId(), staff.getEmail(), Role.STAFF);

    BookingResponse assigned = createBooking(data, customer, 2, 8);
    createBooking(data, customer, 2, 10);
    bookingService.assign(adminUser, assigned.id(), new AssignBookingRequest(staff.getId()));

    PageResponse<BookingResponse> staffPage =
        bookingQueryService.list(staffUser, null, BookingSort.NEWEST, 0, 10);
    assertEquals(List.of(assigned.id()), ids(staffPage));
    assertEquals(1, bookingQueryService.stats(staffUser).total());

    PageResponse<BookingResponse> customerPage =
        bookingQueryService.list(customer, null, BookingSort.NEWEST, 0, 10);
    assertEquals(2, customerPage.totalElements());
    assertEquals(2, bookingQueryService.stats(customer).total());

    assertTrue(jdbcTemplate.queryForObject(
        "select count(*) from bookings where id = ? and assigned_staff_id = ?",
        Long.class,
        assigned.id(),
        staff.getId()
    ) == 1L);
  }

  @Test
  void paginationIndexesExist() {
    for (String index : List.of(
        "idx_bookings_created_at",
        "idx_bookings_customer_created_at",
        "idx_bookings_staff_created_at",
        "idx_bookings_status_rank_created_at",
        "idx_pets_owner_created_at",
        "idx_users_role_created_at",
        "idx_users_deleted_at"
    )) {
      assertEquals(index, jdbcTemplate.queryForObject(
          "select to_regclass('public." + index + "')::text",
          String.class
      ));
    }
  }

  private BookingResponse createBooking(TestData data, CurrentUser customer, int plusDays, int hour) {
    OffsetDateTime scheduledAt = OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        .plusDays(plusDays)
        .withHour(hour)
        .withMinute(0)
        .withSecond(0)
        .withNano(0);
    return bookingService.create(customer, new CreateBookingRequest(
        data.pet().getId(),
        data.service().getId(),
        scheduledAt.toString(),
        "123 Paw Street",
        null
    ));
  }

  private void setStatus(Long bookingId, BookingStatus status) {
    Booking booking = bookings.findById(bookingId).orElseThrow();
    booking.setStatus(status);
    bookings.saveAndFlush(booking);
  }

  private List<Long> ids(PageResponse<BookingResponse> page) {
    return page.content().stream().map(BookingResponse::id).toList();
  }

  private User adminUser() {
    User admin = new User();
    admin.setFullName("Integration Admin");
    admin.setEmail("admin-" + UUID.randomUUID() + "@example.com");
    admin.setPasswordHash("{noop}Password123!");
    admin.setRole(Role.ADMIN);
    return admin;
  }

  private User staffUser() {
    User staff = new User();
    staff.setFullName("Integration Staff");
    staff.setEmail("staff-" + UUID.randomUUID() + "@example.com");
    staff.setPasswordHash("{noop}Password123!");
    staff.setRole(Role.STAFF);
    return staff;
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
    return OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        .plusDays(plusDays)
        .withHour(hour)
        .withMinute(0)
        .withSecond(0)
        .withNano(0);
  }

  private record TestData(User customer, Pet pet, ServiceCatalog service) {}

}
