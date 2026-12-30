package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.AuthDtos.AuthResponse;
import com.example.petservice.auth.AuthDtos.LoginRequest;
import com.example.petservice.auth.token.EmailVerificationTokenRepository;
import com.example.petservice.auth.token.PasswordResetTokenRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceLoginTest {
  @Mock
  private UserRepository users;
  @Mock
  private PasswordEncoder passwordEncoder;
  @Mock
  private JwtService jwtService;
  @Mock
  private AuthTokenService tokenService;
  @Mock
  private RefreshTokenService refreshTokenService;
  @Mock
  private EmailVerificationTokenRepository verificationTokens;
  @Mock
  private PasswordResetTokenRepository resetTokens;
  @Mock
  private AuthMailService mailService;
  @Mock
  private LoginRateLimiter loginRateLimiter;

  private AuthService service(AuthProperties properties) {
    return new AuthService(
        users,
        passwordEncoder,
        jwtService,
        tokenService,
        refreshTokenService,
        verificationTokens,
        resetTokens,
        mailService,
        loginRateLimiter,
        properties
    );
  }

  @Test
  void restoredUserCanLoginWhenRepositoryReturnsActiveUser() {
    AuthProperties properties = new AuthProperties();
    AuthService service = service(properties);
    User user = activeUser();

    when(users.findByEmail("restored.customer@example.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Password123!", "encoded")).thenReturn(true);
    when(refreshTokenService.issue(user)).thenReturn(new RefreshTokenService.IssuedToken(55L, "refresh-token"));
    when(jwtService.generateToken(user, 55L)).thenReturn("access-token");

    AuthResponse response = service.login(
        new LoginRequest("restored.customer@example.com", "Password123!"),
        "127.0.0.1"
    );

    assertEquals("access-token", response.token());
    assertEquals("refresh-token", response.refreshToken());
    assertEquals(12L, response.user().id());
    verify(loginRateLimiter).checkAllowed("127.0.0.1", "restored.customer@example.com");
    verify(loginRateLimiter).reset("127.0.0.1", "restored.customer@example.com");
  }

  @Test
  void failedLoginIsRecordedForRateLimiting() {
    AuthService service = service(new AuthProperties());
    User user = activeUser();
    when(users.findByEmail("restored.customer@example.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

    assertThrows(
        BadCredentialsException.class,
        () -> service.login(new LoginRequest("restored.customer@example.com", "wrong"), "127.0.0.1")
    );

    verify(loginRateLimiter).recordFailure("127.0.0.1", "restored.customer@example.com");
    verify(loginRateLimiter, never()).reset(any(), any());
  }

  @Test
  void unverifiedUserCannotLoginWhenVerificationIsRequired() {
    AuthService service = service(new AuthProperties());
    User user = activeUser();
    user.setEmailVerified(false);
    when(users.findByEmail("restored.customer@example.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Password123!", "encoded")).thenReturn(true);

    assertThrows(
        EmailNotVerifiedException.class,
        () -> service.login(new LoginRequest("restored.customer@example.com", "Password123!"), "127.0.0.1")
    );

    verify(refreshTokenService, never()).issue(any());
    verify(loginRateLimiter, never()).recordFailure(any(), any());
  }

  private User activeUser() {
    User user = new User();
    user.setId(12L);
    user.setFullName("Restored Customer");
    user.setEmail("restored.customer@example.com");
    user.setPasswordHash("encoded");
    user.setRole(Role.CUSTOMER);
    user.setEmailVerified(true);
    return user;
  }
}
