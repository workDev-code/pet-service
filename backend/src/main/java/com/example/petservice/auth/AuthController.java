package com.example.petservice.auth;

import com.example.petservice.auth.AuthDtos.AuthResponse;
import com.example.petservice.auth.AuthDtos.ForgotPasswordRequest;
import com.example.petservice.auth.AuthDtos.LoginRequest;
import com.example.petservice.auth.AuthDtos.LogoutRequest;
import com.example.petservice.auth.AuthDtos.MessageResponse;
import com.example.petservice.auth.AuthDtos.RefreshRequest;
import com.example.petservice.auth.AuthDtos.RegisterRequest;
import com.example.petservice.auth.AuthDtos.ResendVerificationRequest;
import com.example.petservice.auth.AuthDtos.ResetPasswordRequest;
import com.example.petservice.auth.AuthDtos.UserResponse;
import com.example.petservice.auth.AuthDtos.VerifyEmailRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/register")
  AuthResponse register(@Valid @RequestBody RegisterRequest request) {
    return authService.register(request);
  }

  @PostMapping("/login")
  AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
    return authService.login(request, clientIp(httpRequest));
  }

  @PostMapping("/refresh")
  AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
    return authService.refresh(request);
  }

  @PostMapping("/logout")
  MessageResponse logout(@Valid @RequestBody LogoutRequest request) {
    authService.logout(request.refreshToken());
    return new MessageResponse("Signed out");
  }

  @PostMapping("/logout-all")
  MessageResponse logoutAll(@AuthenticationPrincipal AuthUserDetails userDetails) {
    authService.logoutAll(userDetails.currentUser());
    return new MessageResponse("Signed out from all sessions");
  }

  @PostMapping("/forgot-password")
  MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
    return authService.forgotPassword(request);
  }

  @PostMapping("/reset-password")
  MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
    return authService.resetPassword(request);
  }

  @PostMapping("/verify-email")
  MessageResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
    return authService.verifyEmail(request);
  }

  @PostMapping("/resend-verification")
  MessageResponse resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
    return authService.resendVerification(request);
  }

  @GetMapping("/me")
  UserResponse me(@AuthenticationPrincipal AuthUserDetails userDetails) {
    return authService.me(userDetails.currentUser());
  }

  private String clientIp(HttpServletRequest request) {
    String realIp = request.getHeader("X-Real-IP");
    if (realIp != null && !realIp.isBlank()) {
      return realIp.trim();
    }

    String forwardedFor = request.getHeader("X-Forwarded-For");
    if (forwardedFor != null && !forwardedFor.isBlank()) {
      String[] parts = forwardedFor.split(",");
      return parts[parts.length - 1].trim();
    }

    return request.getRemoteAddr();
  }
}
