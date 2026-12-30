package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.AssignBookingRequest;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookingServiceOverlapTest {
  @Mock private BookingRepository bookings;
  @Mock private UserRepository users;
  @Mock private PetRepository pets;
  @Mock private ServiceCatalogRepository services;
  @Mock private BookingMapper mapper;
  @Mock private BookingHistoryService history;
  @Mock private NotificationService notifications;

  private BookingService service;

  @BeforeEach
  void setUp() {
    service = new BookingService(bookings, users, pets, services, mapper, history, notifications);
  }

  @Test
  void createRejectsPetOverlapEvenWhenStartTimesDiffer() {
    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = catalog(21L, 90);
    OffsetDateTime start = OffsetDateTime.now().plusDays(1).withHour(10).withMinute(30).withSecond(0).withNano(0);
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(any(), any(), any())).thenReturn(false);
    when(bookings.existsActiveOverlapForPet(any(), any(), any(), any())).thenReturn(true);

    DuplicatePetBookingException thrown = assertThrows(
        DuplicatePetBookingException.class,
        () -> service.create(new CurrentUser(1L, customer.getEmail(), Role.CUSTOMER), request(11L, 21L, start))
    );

    assertEquals("DUPLICATE_PET_SLOT", thrown.getCode());
  }

  @Test
  void createRejectsServiceOverlapEvenWhenStartTimesDiffer() {
    User customer = user(1L, Role.CUSTOMER);
    Pet pet = pet(11L, customer);
    ServiceCatalog catalog = catalog(21L, 90);
    OffsetDateTime start = OffsetDateTime.now().plusDays(1).withHour(10).withMinute(30).withSecond(0).withNano(0);
    when(users.findById(1L)).thenReturn(Optional.of(customer));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(any(), any(), any())).thenReturn(false);
    when(bookings.existsActiveOverlapForPet(any(), any(), any(), any())).thenReturn(false);
    when(bookings.existsByServiceIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(any(), any(), any())).thenReturn(false);
    when(bookings.existsActiveOverlapForService(any(), any(), any(), any())).thenReturn(true);

    DuplicateServiceSlotException thrown = assertThrows(
        DuplicateServiceSlotException.class,
        () -> service.create(new CurrentUser(1L, customer.getEmail(), Role.CUSTOMER), request(11L, 21L, start))
    );

    assertEquals("DUPLICATE_SERVICE_SLOT", thrown.getCode());
  }

  @Test
  void assignRejectsStaffOverlapEvenWhenStartTimesDiffer() {
    User customer = user(1L, Role.CUSTOMER);
    User admin = user(3L, Role.ADMIN);
    User staff = user(2L, Role.STAFF);
    Booking booking = new Booking();
    booking.setId(50L);
    booking.setCustomer(customer);
    booking.setPet(pet(11L, customer));
    booking.setService(catalog(21L, 90));
    booking.setStatus(BookingStatus.PENDING);
    booking.setScheduledAt(OffsetDateTime.now().plusDays(1).withHour(10).withMinute(30).withSecond(0).withNano(0));
    booking.setScheduledEndAt(booking.getScheduledAt().plusMinutes(90));
    when(bookings.findById(50L)).thenReturn(Optional.of(booking));
    when(users.findById(2L)).thenReturn(Optional.of(staff));
    when(bookings.existsByAssignedStaffIdAndScheduledAtAndStatusNotAndIdNot(anyLong(), any(), any(), anyLong()))
        .thenReturn(false);
    when(bookings.existsActiveOverlapForStaff(anyLong(), anyLong(), any(), any(), any())).thenReturn(true);

    DuplicateStaffSlotException thrown = assertThrows(
        DuplicateStaffSlotException.class,
        () -> service.assign(new CurrentUser(3L, admin.getEmail(), Role.ADMIN), 50L, new AssignBookingRequest(2L))
    );

    assertEquals("DUPLICATE_STAFF_SLOT", thrown.getCode());
  }

  private static CreateBookingRequest request(Long petId, Long serviceId, OffsetDateTime start) {
    return new CreateBookingRequest(petId, serviceId, start.toString(), "123 Paw Street", null);
  }

  private static User user(Long id, Role role) {
    User user = new User();
    user.setId(id);
    user.setRole(role);
    user.setEmail(role.name().toLowerCase() + "@example.com");
    user.setFullName(role.name() + " User");
    return user;
  }

  private static Pet pet(Long id, User owner) {
    Pet pet = new Pet();
    pet.setId(id);
    pet.setOwner(owner);
    pet.setName("Mochi");
    pet.setSpecies("Dog");
    return pet;
  }

  private static ServiceCatalog catalog(Long id, int durationMinutes) {
    ServiceCatalog catalog = new ServiceCatalog();
    catalog.setId(id);
    catalog.setName("Grooming");
    catalog.setDurationMinutes(durationMinutes);
    catalog.setPrice(new BigDecimal("75.00"));
    catalog.setActive(true);
    return catalog;
  }
}
