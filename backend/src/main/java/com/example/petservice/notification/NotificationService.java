package com.example.petservice.notification;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.Booking;
import com.example.petservice.common.NotFoundException;
import com.example.petservice.notification.NotificationDtos.NotificationInboxResponse;
import com.example.petservice.notification.NotificationDtos.NotificationResponse;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
  private final NotificationRepository notifications;
  private final UserRepository users;

  public NotificationService(NotificationRepository notifications, UserRepository users) {
    this.notifications = notifications;
    this.users = users;
  }

  public void bookingSubmitted(Booking booking) {
    create(booking.getCustomer().getId(), booking, NotificationType.BOOKING_SUBMITTED, null);
    for (User admin : users.findByRole(Role.ADMIN)) {
      create(admin.getId(), booking, NotificationType.NEW_BOOKING, booking.getCustomer().getFullName());
    }
  }

  public void staffAssigned(Booking booking) {
    create(
        booking.getCustomer().getId(),
        booking,
        NotificationType.STAFF_ASSIGNED,
        booking.getAssignedStaff().getFullName()
    );
    create(
        booking.getAssignedStaff().getId(),
        booking,
        NotificationType.ASSIGNMENT_RECEIVED,
        booking.getCustomer().getFullName()
    );
  }

  public void bookingCompleted(Booking booking, User actor) {
    if (actor != null && !actor.getId().equals(booking.getCustomer().getId())) {
      create(booking.getCustomer().getId(), booking, NotificationType.BOOKING_COMPLETED, actor.getFullName());
    }
  }

  public void bookingCancelled(Booking booking, User actor) {
    Long actorId = actor == null ? null : actor.getId();
    if (actorId == null || !actorId.equals(booking.getCustomer().getId())) {
      create(booking.getCustomer().getId(), booking, NotificationType.BOOKING_CANCELLED, actorName(actor));
    }
    User staff = booking.getAssignedStaff();
    if (staff != null && (actorId == null || !actorId.equals(staff.getId()))) {
      create(staff.getId(), booking, NotificationType.BOOKING_CANCELLED, actorName(actor));
    }
    if (actor == null || actor.getRole() != Role.ADMIN) {
      for (User admin : users.findByRole(Role.ADMIN)) {
        if (actorId == null || !actorId.equals(admin.getId())) {
          create(admin.getId(), booking, NotificationType.BOOKING_CANCELLED, actorName(actor));
        }
      }
    }
  }

  @Transactional(readOnly = true)
  public NotificationInboxResponse inbox(CurrentUser currentUser) {
    List<NotificationResponse> items = notifications.findTop50ByUserIdOrderByCreatedAtDescIdDesc(currentUser.id())
        .stream()
        .map(this::toResponse)
        .toList();
    return new NotificationInboxResponse(items, notifications.countByUserIdAndReadAtIsNull(currentUser.id()));
  }

  @Transactional
  public void markRead(CurrentUser currentUser, Long id) {
    Notification notification = notifications.findById(id)
        .filter(item -> item.getUserId().equals(currentUser.id()))
        .orElseThrow(() -> new NotFoundException("Notification not found"));
    if (notification.getReadAt() == null) {
      notification.setReadAt(OffsetDateTime.now());
    }
  }

  @Transactional
  public void markAllRead(CurrentUser currentUser) {
    notifications.markAllRead(currentUser.id(), OffsetDateTime.now());
  }

  private void create(Long userId, Booking booking, NotificationType type, String actorName) {
    Notification notification = new Notification();
    notification.setUserId(userId);
    notification.setBookingId(booking.getId());
    notification.setType(type);
    notification.setActorName(actorName);
    notification.setPetName(booking.getPet().getName());
    notifications.save(notification);
  }

  private String actorName(User actor) {
    return actor == null ? "System" : actor.getFullName();
  }

  private NotificationResponse toResponse(Notification notification) {
    return new NotificationResponse(
        notification.getId(),
        notification.getBookingId(),
        notification.getType(),
        notification.getActorName(),
        notification.getPetName(),
        notification.getReadAt() != null,
        notification.getCreatedAt()
    );
  }
}
