package com.example.petservice.availability;

import com.example.petservice.auth.AuthUserDetails;
import com.example.petservice.availability.AvailabilityDtos.AvailabilityResponse;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/availability")
public class AvailabilityController {
  private final AvailabilityService availabilityService;

  public AvailabilityController(AvailabilityService availabilityService) {
    this.availabilityService = availabilityService;
  }

  @GetMapping
  AvailabilityResponse get(
      @AuthenticationPrincipal AuthUserDetails user,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestParam Long serviceId,
      @RequestParam(required = false) Long petId,
      @RequestParam(required = false) Long staffId
  ) {
    return availabilityService.get(user.currentUser(), date, serviceId, petId, staffId);
  }
}
