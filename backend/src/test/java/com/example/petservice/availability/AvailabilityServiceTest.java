package com.example.petservice.availability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.availability.AvailabilityDtos.AvailabilityResponse;
import com.example.petservice.availability.AvailabilityDtos.AvailabilitySlot;
import com.example.petservice.availability.AvailabilityDtos.SlotUnavailableReason;
import com.example.petservice.booking.Booking;
import com.example.petservice.booking.BookingRepository;
import com.example.petservice.common.ForbiddenException;
import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {
  private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate DATE = LocalDate.of(2030, 1, 15);

  @Mock private BookingRepository bookings;
  @Mock private PetRepository pets;
  @Mock private ServiceCatalogRepository services;
  @Mock private UserRepository users;

  private AvailabilityService service;
  private User customer;
  private Pet pet;
  private ServiceCatalog catalog;

  @BeforeEach
  void setUp() {
    service = new AvailabilityService(bookings, pets, services, users, ZONE.getId());
    customer = new User();
    customer.setId(1L);
    customer.setRole(Role.CUSTOMER);
    pet = new Pet();
    pet.setId(11L);
    pet.setOwner(customer);
    catalog = new ServiceCatalog();
    catalog.setId(21L);
    catalog.setDurationMinutes(90);
    catalog.setActive(true);
    catalog.setPrice(new BigDecimal("75.00"));
  }

  @Test
  void marksSlotsThatOverlapExistingPetBookingAsUnavailable() {
    OffsetDateTime bookedStart = DATE.atTime(9, 0).atZone(ZONE).toOffsetDateTime();
    Booking existing = new Booking();
    existing.setPet(pet);
    existing.setService(catalog);
    existing.setScheduledAt(bookedStart);
    existing.setScheduledEndAt(bookedStart.plusMinutes(90));
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));
    when(bookings.findActiveBetween(any(), any(), any())).thenReturn(List.of(existing));

    AvailabilityResponse response = service.get(
        new CurrentUser(1L, "customer@example.com", Role.CUSTOMER),
        DATE,
        21L,
        11L,
        null
    );

    assertEquals(90, response.durationMinutes());
    AvailabilitySlot eight = slotAt(response, 8, 0);
    AvailabilitySlot eightThirty = slotAt(response, 8, 30);
    AvailabilitySlot nine = slotAt(response, 9, 0);
    AvailabilitySlot tenThirty = slotAt(response, 10, 30);

    assertFalse(eight.available());
    assertEquals(SlotUnavailableReason.PET_BUSY, eight.reason());
    assertEquals(SlotUnavailableReason.PET_BUSY, eightThirty.reason());
    assertEquals(SlotUnavailableReason.PET_BUSY, nine.reason());
    assertTrue(tenThirty.available());
  }

  @Test
  void rejectsAnotherCustomersPet() {
    User other = new User();
    other.setId(99L);
    pet.setOwner(other);
    when(services.findById(21L)).thenReturn(Optional.of(catalog));
    when(pets.findById(11L)).thenReturn(Optional.of(pet));

    assertThrows(
        ForbiddenException.class,
        () -> service.get(
            new CurrentUser(1L, "customer@example.com", Role.CUSTOMER),
            DATE,
            21L,
            11L,
            null
        )
    );
  }

  private AvailabilitySlot slotAt(AvailabilityResponse response, int hour, int minute) {
    return response.slots().stream()
        .filter(slot -> slot.startAt().atZoneSameInstant(ZONE).toLocalTime().getHour() == hour)
        .filter(slot -> slot.startAt().atZoneSameInstant(ZONE).toLocalTime().getMinute() == minute)
        .findFirst()
        .orElseThrow();
  }
}
