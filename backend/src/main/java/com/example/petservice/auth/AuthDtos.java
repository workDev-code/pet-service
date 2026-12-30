package com.example.petservice.auth;

import com.example.petservice.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public final class AuthDtos {
  private AuthDtos() {}

  public record RegisterRequest(
      @NotBlank @Size(max = 120) String fullName,
      @NotBlank @Email @Size(max = 160) String email,
      @NotBlank @Size(min = 8, max = 120) String password
  ) {}

  public record LoginRequest(
      @NotBlank @Email String email,
      @NotBlank String password
  ) {}

  public record RefreshRequest(@NotBlank String refreshToken) {}

  public record LogoutRequest(@NotBlank String refreshToken) {}

  public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 160) String email) {}

  public record ResetPasswordRequest(
      @NotBlank String token,
      @NotBlank @Size(min = 8, max = 120) String password
  ) {}

  public record VerifyEmailRequest(@NotBlank String token) {}

  public record ResendVerificationRequest(@NotBlank @Email @Size(max = 160) String email) {}

  public record MessageResponse(String message) {}

  public record AuthResponse(String token, String refreshToken, UserResponse user) {}

  public record UserResponse(
      Long id,
      String fullName,
      String email,
      Role role,
      boolean emailVerified,
      OffsetDateTime createdAt
  ) {}
}
