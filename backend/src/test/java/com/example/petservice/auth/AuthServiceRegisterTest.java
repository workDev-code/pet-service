package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.AuthDtos.AuthResponse;
import com.example.petservice.auth.AuthDtos.RegisterRequest;
import com.example.petservice.auth.token.EmailVerificationToken;
import com.example.petservice.auth.token.EmailVerificationTokenRepository;
import com.example.petservice.auth.token.PasswordResetTokenRepository;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceRegisterTest {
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
  void publicRegistrationAlwaysCreatesCustomerAndSignsInInDemoMode() {
    AuthProperties properties = new AuthProperties();
    properties.setRequireEmailVerification(false);
    AuthService service = service(properties);
    when(users.existsByEmail("new.customer@example.com")).thenReturn(false);
    when(passwordEncoder.encode("Password123!")).thenReturn("encoded");
    when(users.save(any(User.class))).thenAnswer(invocation -> {
      User user = invocation.getArgument(0);
      user.setId(42L);
      return user;
    });
    when(refreshTokenService.issue(any(User.class)))
        .thenReturn(new RefreshTokenService.IssuedToken(70L, "refresh-token"));
    when(jwtService.generateToken(any(User.class), eq(70L))).thenReturn("token");

    AuthResponse response = service.register(
        new RegisterRequest("New Customer", "NEW.CUSTOMER@example.com", "Password123!")
    );

    assertEquals("token", response.token());
    assertEquals("refresh-token", response.refreshToken());
    assertEquals(42L, response.user().id());
    assertEquals(Role.CUSTOMER, response.user().role());

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(users).save(captor.capture());
    assertEquals(Role.CUSTOMER, captor.getValue().getRole());
    assertEquals("new.customer@example.com", captor.getValue().getEmail());
    assertEquals(true, captor.getValue().isEmailVerified());
  }

  @Test
  void registrationRequiresEmailVerificationWhenEnabled() {
    AuthProperties properties = new AuthProperties();
    AuthService service = service(properties);
    when(users.existsByEmail("new.customer@example.com")).thenReturn(false);
    when(passwordEncoder.encode("Password123!")).thenReturn("encoded");
    when(users.save(any(User.class))).thenAnswer(invocation -> {
      User user = invocation.getArgument(0);
      user.setId(42L);
      return user;
    });
    when(tokenService.generate()).thenReturn("raw-verification-token");
    when(tokenService.hash("raw-verification-token")).thenReturn("hashed-token");
    when(verificationTokens.saveAndFlush(any(EmailVerificationToken.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    AuthResponse response = service.register(
        new RegisterRequest("New Customer", "new.customer@example.com", "Password123!")
    );

    assertNull(response.token());
    assertNull(response.refreshToken());
    assertEquals(false, response.user().emailVerified());
    verify(verificationTokens).markAllUsedByUserId(eq(42L), any(OffsetDateTime.class));
    verify(mailService).sendVerificationEmail("new.customer@example.com", "raw-verification-token");
  }

  @Test
  void publicRegistrationRejectsDuplicateEmail() {
    AuthService service = service(new AuthProperties());
    when(users.existsByEmail("existing@example.com")).thenReturn(true);

    assertThrows(
        BadRequestException.class,
        () -> service.register(new RegisterRequest("Existing", "existing@example.com", "Password123!"))
    );
  }
}
