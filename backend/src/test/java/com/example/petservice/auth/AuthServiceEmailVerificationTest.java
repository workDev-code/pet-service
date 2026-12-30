package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.AuthDtos.MessageResponse;
import com.example.petservice.auth.AuthDtos.ResendVerificationRequest;
import com.example.petservice.auth.AuthDtos.VerifyEmailRequest;
import com.example.petservice.auth.token.EmailVerificationToken;
import com.example.petservice.auth.token.EmailVerificationTokenRepository;
import com.example.petservice.auth.token.PasswordResetTokenRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceEmailVerificationTest {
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

  private AuthService service() {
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
        new AuthProperties()
    );
  }

  @Test
  void verifyEmailMarksUserVerifiedAndConsumesTokens() {
    User user = unverifiedUser();
    EmailVerificationToken token = verificationToken(user, OffsetDateTime.now().plusHours(1));
    when(tokenService.hash("raw-verify-token")).thenReturn("hashed-verify-token");
    when(verificationTokens.findByTokenHash("hashed-verify-token")).thenReturn(Optional.of(token));
    when(users.findById(5L)).thenReturn(Optional.of(user));

    MessageResponse response = service().verifyEmail(new VerifyEmailRequest("raw-verify-token"));

    assertEquals("Email verified successfully", response.message());
    assertTrue(user.isEmailVerified());
    verify(users).save(user);
    verify(verificationTokens).markAllUsedByUserId(eq(5L), any(OffsetDateTime.class));
  }

  @Test
  void verifyEmailRejectsExpiredToken() {
    User user = unverifiedUser();
    EmailVerificationToken token = verificationToken(user, OffsetDateTime.now().minusSeconds(1));
    when(tokenService.hash("raw-verify-token")).thenReturn("hashed-verify-token");
    when(verificationTokens.findByTokenHash("hashed-verify-token")).thenReturn(Optional.of(token));

    assertThrows(
        InvalidEmailVerificationException.class,
        () -> service().verifyEmail(new VerifyEmailRequest("raw-verify-token"))
    );
    verify(users, never()).save(any());
  }

  @Test
  void resendVerificationReplacesPreviousTokenAndSendsEmail() {
    User user = unverifiedUser();
    when(users.findByEmail("unverified@example.com")).thenReturn(Optional.of(user));
    when(tokenService.generate()).thenReturn("new-raw-token");
    when(tokenService.hash("new-raw-token")).thenReturn("new-hashed-token");
    when(verificationTokens.saveAndFlush(any(EmailVerificationToken.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    MessageResponse response = service().resendVerification(
        new ResendVerificationRequest("Unverified@Example.com")
    );

    assertEquals(
        "If the email exists and is not verified, a verification link has been sent",
        response.message()
    );
    verify(verificationTokens).markAllUsedByUserId(eq(5L), any(OffsetDateTime.class));
    verify(mailService).sendVerificationEmail("unverified@example.com", "new-raw-token");
  }

  @Test
  void resendVerificationDoesNothingForVerifiedUser() {
    User user = unverifiedUser();
    user.setEmailVerified(true);
    when(users.findByEmail("unverified@example.com")).thenReturn(Optional.of(user));

    service().resendVerification(new ResendVerificationRequest("unverified@example.com"));

    verify(mailService, never()).sendVerificationEmail(any(), any());
  }

  private EmailVerificationToken verificationToken(User user, OffsetDateTime expiresAt) {
    EmailVerificationToken token = new EmailVerificationToken();
    token.setUser(user);
    token.setTokenHash("hashed-verify-token");
    token.setExpiresAt(expiresAt);
    return token;
  }

  private User unverifiedUser() {
    User user = new User();
    user.setId(5L);
    user.setFullName("Unverified");
    user.setEmail("unverified@example.com");
    user.setRole(Role.CUSTOMER);
    user.setEmailVerified(false);
    return user;
  }
}
