package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.booking.BookingDtos.SimplePet;
import com.example.petservice.booking.BookingDtos.SimpleService;
import com.example.petservice.booking.BookingDtos.SimpleUser;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.notification.NotificationService;
import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookingServiceCreateTest {
  @Mock
  private BookingRepository bookings;

  @Mock
  private UserRepository users;

  @Mock
  private PetRepository pets;

  @Mock
  private ServiceCatalogRepository services;

  @Mock
  private BookingMapper mapper;

  @Mock
  private BookingHistoryService history;

  @Mock
  private NotificationService notifications;

  @Test
  void createRejectsDuplicatePetSlot() {
    BookingService service = new BookingService(bookings, users, pets, services, mapper, history, notifications);
    CurrentUser currentUser = new CurrentUser(1L, "customer@example.com", Role.CUSTOMER);
    CreateBookingRequest request = new CreateBookingRequest(
        11L,
        21L,
        OffsetDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0).toString(),
        "123 Paw Street",
        null
    );

    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = service(21L, true, new BigDecimal("45.00"));
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        any(),
        any(),
        any()
    )).thenReturn(true);

    DuplicatePetBookingException ex =
        assertThrows(DuplicatePetBookingException.class, () -> service.create(currentUser, request));

    assertEquals("DUPLICATE_PET_SLOT", ex.getCode());
    assertEquals(org.springframework.http.HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void createRejectsWhenServiceDurationExceedsWorkingHours() {
    BookingService service = new BookingService(bookings, users, pets, services, mapper, history, notifications);
    CurrentUser currentUser = new CurrentUser(1L, "customer@example.com", Role.CUSTOMER);
    CreateBookingRequest request = new CreateBookingRequest(
        11L,
        21L,
        OffsetDateTime.now().plusDays(1).withHour(16).withMinute(0).withSecond(0).withNano(0).toString(),
        "123 Paw Street",
        null
    );

    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = service(21L, true, new BigDecimal("45.00"));
    catalog.setDurationMinutes(90);
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));

    BadRequestException ex = assertThrows(BadRequestException.class, () -> service.create(currentUser, request));

    assertEquals("Service must finish within working hours", ex.getMessage());
  }

  @Test
  void createTranslatesDuplicateServiceSlotFromConstraintViolation() {
    BookingService service = new BookingService(bookings, users, pets, services, mapper, history, notifications);
    CurrentUser currentUser = new CurrentUser(1L, "customer@example.com", Role.CUSTOMER);
    OffsetDateTime scheduledAt = OffsetDateTime.now().plusDays(1).withHour(15).withMinute(30).withSecond(0).withNano(0);
    CreateBookingRequest request = new CreateBookingRequest(
        11L,
        21L,
        scheduledAt.toString(),
        "123 Paw Street",
        null
    );

    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = service(21L, true, new BigDecimal("45.00"));
    catalog.setDurationMinutes(90);
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        any(),
        any(),
        any()
    )).thenReturn(false);
    when(bookings.saveAndFlush(any())).thenThrow(new org.springframework.dao.DataIntegrityViolationException(
        "duplicate service slot",
        new RuntimeException("ERROR: duplicate key value violates unique constraint \"ux_bookings_service_scheduled_active\"")
    ));

    DuplicateServiceSlotException ex =
        assertThrows(DuplicateServiceSlotException.class, () -> service.create(currentUser, request));

    assertEquals("DUPLICATE_SERVICE_SLOT", ex.getCode());
    assertEquals(org.springframework.http.HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void createSetsPendingStatusAndPriceFromService() {
    BookingService service = new BookingService(bookings, users, pets, services, mapper, history, notifications);
    CurrentUser currentUser = new CurrentUser(1L, "customer@example.com", Role.CUSTOMER);
    OffsetDateTime scheduledAt = OffsetDateTime.now().plusDays(1).withHour(11).withMinute(0).withSecond(0).withNano(0);
    CreateBookingRequest request = new CreateBookingRequest(
        11L,
        21L,
        scheduledAt.toString(),
        "123 Paw Street",
        "Handle gently"
    );

    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = service(21L, true, new BigDecimal("75.00"));
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        any(),
        any(),
        any()
    )).thenReturn(false);
    when(bookings.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(mapper.toResponse(any())).thenReturn(
        new BookingResponse(
            99L,
            new SimpleUser(1L, "Customer", "customer@example.com"),
            new SimplePet(11L, "Mochi", "Dog", "Poodle"),
            new SimpleService(21L, "Full Grooming", new BigDecimal("75.00"), 120),
            null,
            scheduledAt,
            scheduledAt.plusMinutes(120),
            120,
            "123 Paw Street",
            "Handle gently",
            BookingStatus.PENDING,
            new BigDecimal("75.00"),
            OffsetDateTime.now(),
            OffsetDateTime.now()
        )
    );

    BookingResponse response = service.create(currentUser, request);

    assertEquals(99L, response.id());
    assertEquals(new BigDecimal("75.00"), response.price());

    ArgumentCaptor<Booking> captor = ArgumentCaptor.forClass(Booking.class);
    verify(bookings).saveAndFlush(captor.capture());
    Booking saved = captor.getValue();
    assertEquals(BookingStatus.PENDING, saved.getStatus());
    assertEquals(new BigDecimal("75.00"), saved.getPrice());
    assertEquals("123 Paw Street", saved.getAddress());
    assertEquals("Handle gently", saved.getNotes());
    assertEquals(120, saved.getDurationMinutes());
    assertEquals(scheduledAt.plusMinutes(120), saved.getScheduledEndAt());
    assertEquals(saved.getScheduledEndAt(), response.scheduledEndAt());
    assertEquals(120, response.durationMinutes());
  }

  @Test
  void createAllowsServiceThatEndsExactlyAtWorkingHoursBoundary() {
    BookingService service = new BookingService(bookings, users, pets, services, mapper, history, notifications);
    CurrentUser currentUser = new CurrentUser(1L, "customer@example.com", Role.CUSTOMER);
    OffsetDateTime scheduledAt = OffsetDateTime.now().plusDays(1).withHour(15).withMinute(30).withSecond(0).withNano(0);
    CreateBookingRequest request = new CreateBookingRequest(
        11L,
        21L,
        scheduledAt.toString(),
        "123 Paw Street",
        "Boundary fit"
    );

    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = service(21L, true, new BigDecimal("75.00"));
    catalog.setDurationMinutes(90);
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        any(),
        any(),
        any()
    )).thenReturn(false);
    when(bookings.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(mapper.toResponse(any())).thenReturn(
        new BookingResponse(
            100L,
            new SimpleUser(1L, "Customer", "customer@example.com"),
            new SimplePet(11L, "Mochi", "Dog", "Poodle"),
            new SimpleService(21L, "Full Grooming", new BigDecimal("75.00"), 90),
            null,
            scheduledAt,
            scheduledAt.plusMinutes(90),
            90,
            "123 Paw Street",
            "Boundary fit",
            BookingStatus.PENDING,
            new BigDecimal("75.00"),
            OffsetDateTime.now(),
            OffsetDateTime.now()
        )
    );

    BookingResponse response = service.create(currentUser, request);

    assertEquals(100L, response.id());
    assertEquals(BookingStatus.PENDING, response.status());
    assertTrue(response.scheduledAt().isEqual(scheduledAt));
  }

  private static User user(Long id, Role role) {
    User user = new User();
    user.setId(id);
    user.setRole(role);
    user.setEmail("customer@example.com");
    user.setFullName("Customer");
    return user;
  }

  private static Pet pet(Long id, User owner) {
    Pet pet = new Pet();
    pet.setId(id);
    pet.setOwner(owner);
    pet.setName("Mochi");
    pet.setSpecies("Dog");
    pet.setBreed("Poodle");
    return pet;
  }

  private static ServiceCatalog service(Long id, boolean active, BigDecimal price) {
    ServiceCatalog service = new ServiceCatalog();
    service.setId(id);
    service.setName("Full Grooming");
    service.setActive(active);
    service.setPrice(price);
    service.setDurationMinutes(120);
    return service;
  }
}
