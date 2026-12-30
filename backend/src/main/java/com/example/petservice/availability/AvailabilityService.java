package com.example.petservice.availability;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.availability.AvailabilityDtos.AvailabilityResponse;
import com.example.petservice.availability.AvailabilityDtos.AvailabilitySlot;
import com.example.petservice.availability.AvailabilityDtos.SlotUnavailableReason;
import com.example.petservice.booking.Booking;
import com.example.petservice.booking.BookingRepository;
import com.example.petservice.booking.BookingStatus;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.common.ForbiddenException;
import com.example.petservice.common.NotFoundException;
import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AvailabilityService {
  private static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
  private static final LocalTime CLOSING_TIME = LocalTime.of(17, 0);
  private static final int SLOT_STEP_MINUTES = 30;

  private final BookingRepository bookings;
  private final PetRepository pets;
  private final ServiceCatalogRepository services;
  private final UserRepository users;
  private final ZoneId zone;

  public AvailabilityService(
      BookingRepository bookings,
      PetRepository pets,
      ServiceCatalogRepository services,
      UserRepository users,
      @Value("${app.booking.zone:Asia/Ho_Chi_Minh}") String zone
  ) {
    this.bookings = bookings;
    this.pets = pets;
    this.services = services;
    this.users = users;
    this.zone = ZoneId.of(zone);
  }

  @Transactional(readOnly = true)
  public AvailabilityResponse get(
      CurrentUser currentUser,
      LocalDate date,
      Long serviceId,
      Long petId,
      Long staffId
  ) {
    ServiceCatalog service = services.findById(serviceId)
        .filter(ServiceCatalog::isActive)
        .orElseThrow(() -> new NotFoundException("Service not found"));

    if (currentUser.role() == Role.CUSTOMER && petId == null) {
      throw new BadRequestException("Pet is required to check availability");
    }
    if (petId != null) {
      Pet pet = pets.findById(petId).orElseThrow(() -> new NotFoundException("Pet not found"));
      if (currentUser.role() == Role.CUSTOMER && !pet.getOwner().getId().equals(currentUser.id())) {
        throw new ForbiddenException("Cannot check availability for another customer's pet");
      }
    }

    Long effectiveStaffId = resolveStaffId(currentUser, staffId);
    OffsetDateTime dayStart = date.atStartOfDay(zone).toOffsetDateTime();
    OffsetDateTime dayEnd = date.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
    List<Booking> dayBookings = bookings.findActiveBetween(dayStart, dayEnd, BookingStatus.CANCELLED);

    List<AvailabilitySlot> slots = new ArrayList<>();
    for (LocalTime time = OPENING_TIME; !time.plusMinutes(service.getDurationMinutes()).isAfter(CLOSING_TIME);
         time = time.plusMinutes(SLOT_STEP_MINUTES)) {
      OffsetDateTime startAt = date.atTime(time).atZone(zone).toOffsetDateTime();
      OffsetDateTime endAt = startAt.plusMinutes(service.getDurationMinutes());
      SlotUnavailableReason reason = unavailableReason(
          currentUser,
          dayBookings,
          petId,
          service.getId(),
          effectiveStaffId,
          startAt,
          endAt
      );
      slots.add(new AvailabilitySlot(startAt, endAt, reason == null, reason));
    }

    return new AvailabilityResponse(
        date,
        zone.getId(),
        service.getId(),
        service.getDurationMinutes(),
        slots
    );
  }

  private Long resolveStaffId(CurrentUser currentUser, Long requestedStaffId) {
    if (requestedStaffId == null) {
      return null;
    }
    if (currentUser.role() == Role.CUSTOMER) {
      throw new ForbiddenException("Customers cannot check staff availability");
    }
    if (currentUser.role() == Role.STAFF && !requestedStaffId.equals(currentUser.id())) {
      throw new ForbiddenException("Staff can only check their own availability");
    }
    User staff = users.findById(requestedStaffId)
        .filter(user -> user.getRole() == Role.STAFF)
        .orElseThrow(() -> new BadRequestException("Staff user not found"));
    return staff.getId();
  }

  private SlotUnavailableReason unavailableReason(
      CurrentUser currentUser,
      List<Booking> dayBookings,
      Long petId,
      Long serviceId,
      Long staffId,
      OffsetDateTime startAt,
      OffsetDateTime endAt
  ) {
    if (!startAt.isAfter(OffsetDateTime.now())) {
      return SlotUnavailableReason.PAST;
    }
    if (petId != null && dayBookings.stream().anyMatch(booking ->
        booking.getPet().getId().equals(petId) && overlaps(booking, startAt, endAt))) {
      return SlotUnavailableReason.PET_BUSY;
    }
    if (dayBookings.stream().anyMatch(booking ->
        booking.getService().getId().equals(serviceId) && overlaps(booking, startAt, endAt))) {
      return SlotUnavailableReason.SERVICE_BUSY;
    }
    if (staffId != null && dayBookings.stream().anyMatch(booking ->
        booking.getAssignedStaff() != null
            && booking.getAssignedStaff().getId().equals(staffId)
            && overlaps(booking, startAt, endAt))) {
      return SlotUnavailableReason.STAFF_BUSY;
    }
    return null;
  }

  private boolean overlaps(Booking booking, OffsetDateTime startAt, OffsetDateTime endAt) {
    return booking.getScheduledAt().isBefore(endAt) && booking.getScheduledEndAt().isAfter(startAt);
  }
}
