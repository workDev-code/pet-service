package com.example.petservice.booking;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.AssignBookingRequest;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.CreateBookingRequest;
import com.example.petservice.booking.BookingDtos.UpdateBookingStatusRequest;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.common.ForbiddenException;
import com.example.petservice.common.NotFoundException;
import com.example.petservice.notification.NotificationService;
import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  private static final LocalTime WORKING_HOURS_START = LocalTime.of(8, 0);
  private static final LocalTime WORKING_HOURS_END = LocalTime.of(17, 0);

  private final BookingRepository bookings;
  private final UserRepository users;
  private final PetRepository pets;
  private final ServiceCatalogRepository services;
  private final BookingMapper mapper;
  private final BookingHistoryService history;
  private final NotificationService notifications;
  private final ZoneId bookingZone;

  BookingService(
      BookingRepository bookings,
      UserRepository users,
      PetRepository pets,
      ServiceCatalogRepository services,
      BookingMapper mapper,
      BookingHistoryService history,
      NotificationService notifications
  ) {
    this(bookings, users, pets, services, mapper, history, notifications, "Asia/Ho_Chi_Minh");
  }

  @Autowired
  public BookingService(
      BookingRepository bookings,
      UserRepository users,
      PetRepository pets,
      ServiceCatalogRepository services,
      BookingMapper mapper,
      BookingHistoryService history,
      NotificationService notifications,
      @Value("${app.booking.zone:Asia/Ho_Chi_Minh}") String bookingZone
  ) {
    this.bookings = bookings;
    this.users = users;
    this.pets = pets;
    this.services = services;
    this.mapper = mapper;
    this.history = history;
    this.notifications = notifications;
    this.bookingZone = ZoneId.of(bookingZone);
  }

  @Transactional
  public BookingResponse create(CurrentUser currentUser, CreateBookingRequest request) {
    if (currentUser.role() != Role.CUSTOMER) {
      throw new ForbiddenException("Only customers can create bookings");
    }
    User customer = users.findById(currentUser.id()).orElseThrow(() -> new NotFoundException("Customer not found"));
    Pet pet = pets.findById(request.petId()).orElseThrow(() -> new NotFoundException("Pet not found"));
    if (!pet.getOwner().getId().equals(currentUser.id())) {
      throw new ForbiddenException("Cannot book for another customer's pet");
    }
    ServiceCatalog service = services.findById(request.serviceId())
        .orElseThrow(() -> new NotFoundException("Service not found"));
    if (!service.isActive()) {
      throw new BadRequestException("Service is inactive");
    }

    OffsetDateTime scheduledAt = parseScheduledAt(request.scheduledAt());
    OffsetDateTime scheduledEndAt = scheduledAt.plusMinutes(service.getDurationMinutes());
    requireFutureScheduledAt(scheduledAt);
    requireWithinWorkingHours(scheduledAt);
    requireServiceFitsWithinWorkingHours(scheduledAt, service);
    requireAvailableCreateSlot(pet.getId(), service.getId(), scheduledAt, scheduledEndAt);

    Booking booking = new Booking();
    booking.setCustomer(customer);
    booking.setPet(pet);
    booking.setService(service);
    booking.setScheduledAt(scheduledAt);
    booking.setScheduledEndAt(scheduledEndAt);
    booking.setDurationMinutes(service.getDurationMinutes());
    booking.setAddress(request.address());
    booking.setNotes(request.notes());
    booking.setStatus(BookingStatus.PENDING);
    booking.setPrice(service.getPrice());
    booking.setDeletedAt(null);
    try {
      Booking saved = bookings.saveAndFlush(booking);
      history.record(saved, BookingEventType.CREATED, null, BookingStatus.PENDING, customer, customer.getEmail(), null);
      notifications.bookingSubmitted(saved);
      return mapper.toResponse(saved);
    } catch (DataIntegrityViolationException ex) {
      throw translateBookingConstraint(ex);
    }
  }

  @Transactional(readOnly = true)
  public List<BookingResponse> list(CurrentUser currentUser) {
    List<Booking> visible = switch (currentUser.role()) {
      case ADMIN -> bookings.findAllByOrderByCreatedAtDescIdDesc();
      case STAFF -> bookings.findByAssignedStaffIdOrderByCreatedAtDescIdDesc(currentUser.id());
      case CUSTOMER -> bookings.findByCustomerIdOrderByCreatedAtDescIdDesc(currentUser.id());
    };
    return visible.stream().map(mapper::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public BookingResponse get(CurrentUser currentUser, Long id) {
    Booking booking = bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking not found"));
    requireVisible(currentUser, booking);
    return mapper.toResponse(booking);
  }

  @Transactional
  public BookingResponse assign(CurrentUser currentUser, Long id, AssignBookingRequest request) {
    if (currentUser.role() != Role.ADMIN) {
      throw new ForbiddenException("Only admins can assign staff");
    }
    Booking booking = bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking not found"));
    User staff = users.findById(request.staffId())
        .filter(user -> user.getRole() == Role.STAFF)
        .orElseThrow(() -> new BadRequestException("Staff user not found"));
    if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.COMPLETED) {
      throw new BadRequestException("Cannot assign a completed or cancelled booking");
    }
    if (bookings.existsByAssignedStaffIdAndScheduledAtAndStatusNotAndIdNot(
        staff.getId(),
        booking.getScheduledAt(),
        BookingStatus.CANCELLED,
        booking.getId()
    ) || bookings.existsActiveOverlapForStaff(
        staff.getId(),
        booking.getId(),
        booking.getScheduledAt(),
        booking.getScheduledEndAt(),
        BookingStatus.CANCELLED
    )) {
      throw new DuplicateStaffSlotException();
    }
    BookingStatus previousStatus = booking.getStatus();
    User actor = actor(currentUser);
    booking.setAssignedStaff(staff);
    booking.setStatus(BookingStatus.ASSIGNED);
    booking.setUpdatedAt(OffsetDateTime.now());
    try {
      Booking saved = bookings.saveAndFlush(booking);
      history.record(saved, BookingEventType.ASSIGNED, previousStatus, BookingStatus.ASSIGNED, actor, currentUser.email(), staff);
      notifications.staffAssigned(saved);
      return mapper.toResponse(saved);
    } catch (DataIntegrityViolationException ex) {
      throw translateBookingConstraint(ex);
    }
  }

  @Transactional
  public BookingResponse updateStatus(CurrentUser currentUser, Long id, UpdateBookingStatusRequest request) {
    Booking booking = bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking not found"));
    authorizeStatusChange(currentUser, booking, request.status());
    if (booking.getStatus() == request.status()) {
      return mapper.toResponse(booking);
    }
    if (isTerminal(booking.getStatus())) {
      throw new BadRequestException("Booking is already completed or cancelled");
    }

    BookingStatus previousStatus = booking.getStatus();
    User actor = actor(currentUser);
    booking.setStatus(request.status());
    booking.setUpdatedAt(OffsetDateTime.now());
    bookings.saveAndFlush(booking);
    BookingEventType eventType = request.status() == BookingStatus.COMPLETED
        ? BookingEventType.COMPLETED
        : BookingEventType.CANCELLED;
    history.record(booking, eventType, previousStatus, request.status(), actor, currentUser.email(), booking.getAssignedStaff());
    if (request.status() == BookingStatus.COMPLETED) {
      notifications.bookingCompleted(booking, actor);
    } else {
      notifications.bookingCancelled(booking, actor);
    }
    return mapper.toResponse(booking);
  }

  private void authorizeStatusChange(CurrentUser currentUser, Booking booking, BookingStatus targetStatus) {
    switch (currentUser.role()) {
      case CUSTOMER -> {
        if (!booking.getCustomer().getId().equals(currentUser.id())
            || targetStatus != BookingStatus.CANCELLED) {
          throw new ForbiddenException("Customers can only cancel their own bookings");
        }
      }
      case STAFF -> {
        if (booking.getAssignedStaff() == null || !booking.getAssignedStaff().getId().equals(currentUser.id())) {
          throw new ForbiddenException("Staff can only update assigned bookings");
        }
        if (targetStatus != BookingStatus.COMPLETED && targetStatus != BookingStatus.CANCELLED) {
          throw new BadRequestException("Staff can only complete or cancel assigned bookings");
        }
        if (booking.getStatus() != BookingStatus.ASSIGNED && booking.getStatus() != targetStatus) {
          throw new BadRequestException("Staff can only update assigned bookings");
        }
      }
      case ADMIN -> {
        if (targetStatus != BookingStatus.COMPLETED && targetStatus != BookingStatus.CANCELLED) {
          throw new BadRequestException("Admins can only complete or cancel bookings");
        }
      }
    }
  }

  private boolean isTerminal(BookingStatus status) {
    return status == BookingStatus.COMPLETED || status == BookingStatus.CANCELLED;
  }

  @Transactional
  public void delete(CurrentUser currentUser, Long id) {
    if (currentUser.role() != Role.ADMIN) {
      throw new ForbiddenException("Only admins can delete bookings");
    }
    Booking booking = bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking not found"));
    bookings.delete(booking);
  }

  private void requireVisible(CurrentUser currentUser, Booking booking) {
    boolean visible = switch (currentUser.role()) {
      case ADMIN -> true;
      case STAFF -> booking.getAssignedStaff() != null
          && booking.getAssignedStaff().getId().equals(currentUser.id());
      case CUSTOMER -> booking.getCustomer().getId().equals(currentUser.id());
    };
    if (!visible) {
      throw new ForbiddenException("Booking is not visible to this user");
    }
  }

  private OffsetDateTime parseScheduledAt(String value) {
    try {
      return OffsetDateTime.parse(value);
    } catch (DateTimeParseException ignored) {
      try {
        return LocalDateTime.parse(value).atZone(bookingZone).toOffsetDateTime();
      } catch (DateTimeParseException ex) {
        throw new InvalidScheduledAtException();
      }
    }
  }

  private void requireFutureScheduledAt(OffsetDateTime scheduledAt) {
    if (!scheduledAt.isAfter(OffsetDateTime.now())) {
      throw new InvalidScheduledAtException();
    }
  }

  private void requireAvailableCreateSlot(
      Long petId,
      Long serviceId,
      OffsetDateTime scheduledAt,
      OffsetDateTime scheduledEndAt
  ) {
    if (bookings.existsByPetIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        petId,
        scheduledAt,
        BookingStatus.CANCELLED
    ) || bookings.existsActiveOverlapForPet(
        petId,
        scheduledAt,
        scheduledEndAt,
        BookingStatus.CANCELLED
    )) {
      throw new DuplicatePetBookingException();
    }
    if (bookings.existsByServiceIdAndScheduledAtAndStatusNotAndDeletedAtIsNull(
        serviceId,
        scheduledAt,
        BookingStatus.CANCELLED
    ) || bookings.existsActiveOverlapForService(
        serviceId,
        scheduledAt,
        scheduledEndAt,
        BookingStatus.CANCELLED
    )) {
      throw new DuplicateServiceSlotException();
    }
  }

  private void requireWithinWorkingHours(OffsetDateTime scheduledAt) {
    LocalTime scheduledTime = scheduledAt.atZoneSameInstant(bookingZone).toLocalTime();
    if (scheduledTime.isBefore(WORKING_HOURS_START) || scheduledTime.isAfter(WORKING_HOURS_END)) {
      throw new BadRequestException("Bookings are allowed only from 08:00 to 17:00");
    }
  }

  private void requireServiceFitsWithinWorkingHours(OffsetDateTime scheduledAt, ServiceCatalog service) {
    LocalTime scheduledTime = scheduledAt.atZoneSameInstant(bookingZone).toLocalTime();
    LocalTime endTime = scheduledTime.plusMinutes(service.getDurationMinutes());
    if (scheduledTime.isBefore(WORKING_HOURS_START) || endTime.isAfter(WORKING_HOURS_END)) {
      throw new BadRequestException("Service must finish within working hours");
    }
  }

  private User actor(CurrentUser currentUser) {
    return users.findById(currentUser.id()).orElseGet(() -> {
      User fallback = new User();
      fallback.setId(currentUser.id());
      fallback.setEmail(currentUser.email());
      fallback.setFullName(currentUser.email());
      fallback.setRole(currentUser.role());
      return fallback;
    });
  }

  private RuntimeException translateBookingConstraint(DataIntegrityViolationException ex) {
    String message = ex.getMostSpecificCause().getMessage();
    if (message != null) {
      if (message.contains("ux_bookings_pet_scheduled_active") || message.contains("ex_bookings_pet_time")) {
        return new DuplicatePetBookingException();
      }
      if (message.contains("ux_bookings_service_scheduled_active") || message.contains("ex_bookings_service_time")) {
        return new DuplicateServiceSlotException();
      }
      if (message.contains("ux_bookings_staff_scheduled_active") || message.contains("ex_bookings_staff_time")) {
        return new DuplicateStaffSlotException();
      }
    }
    return ex;
  }
}
