package com.example.petservice.notification;

import com.example.petservice.auth.AuthUserDetails;
import com.example.petservice.notification.NotificationDtos.NotificationInboxResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
  private final NotificationService notificationService;

  public NotificationController(NotificationService notificationService) {
    this.notificationService = notificationService;
  }

  @GetMapping
  NotificationInboxResponse inbox(@AuthenticationPrincipal AuthUserDetails user) {
    return notificationService.inbox(user.currentUser());
  }

  @PatchMapping("/{id}/read")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void markRead(@AuthenticationPrincipal AuthUserDetails user, @PathVariable Long id) {
    notificationService.markRead(user.currentUser(), id);
  }

  @PostMapping("/read-all")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void markAllRead(@AuthenticationPrincipal AuthUserDetails user) {
    notificationService.markAllRead(user.currentUser());
  }
}
