package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.AuthDtos.ForgotPasswordRequest;
import com.example.petservice.auth.AuthDtos.MessageResponse;
import com.example.petservice.auth.AuthDtos.ResetPasswordRequest;
import com.example.petservice.auth.token.EmailVerificationTokenRepository;
import com.example.petservice.auth.token.PasswordResetToken;
import com.example.petservice.auth.token.PasswordResetTokenRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServicePasswordResetTest {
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
  void forgotPasswordCreatesHashedTokenAndSendsEmail() {
    User user = user();
    when(users.findByEmail("customer@example.com")).thenReturn(Optional.of(user));
    when(tokenService.generate()).thenReturn("raw-reset-token");
    when(tokenService.hash("raw-reset-token")).thenReturn("hashed-reset-token");
    when(resetTokens.saveAndFlush(any(PasswordResetToken.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    MessageResponse response = service().forgotPassword(new ForgotPasswordRequest("Customer@Example.com"));

    assertEquals("If the email exists, a password reset link has been sent", response.message());
    verify(resetTokens).markAllUsedByUserId(eq(5L), any(OffsetDateTime.class));
    ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
    verify(resetTokens).saveAndFlush(captor.capture());
    assertEquals("hashed-reset-token", captor.getValue().getTokenHash());
    assertTrue(captor.getValue().getExpiresAt().isAfter(OffsetDateTime.now()));
    verify(mailService).sendPasswordResetEmail("customer@example.com", "raw-reset-token");
  }

  @Test
  void forgotPasswordDoesNotRevealUnknownEmail() {
    when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());

    MessageResponse response = service().forgotPassword(new ForgotPasswordRequest("missing@example.com"));

    assertEquals("If the email exists, a password reset link has been sent", response.message());
    verifyNoInteractions(mailService);
  }

  @Test
  void resetPasswordUpdatesPasswordAndRevokesAllSessions() {
    User user = user();
    PasswordResetToken token = resetToken(user, OffsetDateTime.now().plusMinutes(30));
    when(tokenService.hash("raw-reset-token")).thenReturn("hashed-reset-token");
    when(resetTokens.findByTokenHash("hashed-reset-token")).thenReturn(Optional.of(token));
    when(users.findById(5L)).thenReturn(Optional.of(user));
    when(passwordEncoder.encode("NewPassword123!")).thenReturn("new-password-hash");

    MessageResponse response = service().resetPassword(
        new ResetPasswordRequest("raw-reset-token", "NewPassword123!")
    );

    assertEquals("Password has been reset. Please sign in again.", response.message());
    assertEquals("new-password-hash", user.getPasswordHash());
    verify(users).save(user);
    verify(resetTokens).markAllUsedByUserId(eq(5L), any(OffsetDateTime.class));
    verify(refreshTokenService).revokeAll(5L);
  }

  @Test
  void resetPasswordRejectsUsedToken() {
    User user = user();
    PasswordResetToken token = resetToken(user, OffsetDateTime.now().plusMinutes(30));
    token.setUsedAt(OffsetDateTime.now().minusMinutes(1));
    when(tokenService.hash("raw-reset-token")).thenReturn("hashed-reset-token");
    when(resetTokens.findByTokenHash("hashed-reset-token")).thenReturn(Optional.of(token));

    assertThrows(
        InvalidPasswordResetTokenException.class,
        () -> service().resetPassword(new ResetPasswordRequest("raw-reset-token", "NewPassword123!"))
    );
    verify(users, never()).save(any());
    verify(refreshTokenService, never()).revokeAll(any());
  }

  @Test
  void resetPasswordRejectsExpiredToken() {
    User user = user();
    PasswordResetToken token = resetToken(user, OffsetDateTime.now().minusSeconds(1));
    when(tokenService.hash("raw-reset-token")).thenReturn("hashed-reset-token");
    when(resetTokens.findByTokenHash("hashed-reset-token")).thenReturn(Optional.of(token));

    assertThrows(
        InvalidPasswordResetTokenException.class,
        () -> service().resetPassword(new ResetPasswordRequest("raw-reset-token", "NewPassword123!"))
    );
  }

  private PasswordResetToken resetToken(User user, OffsetDateTime expiresAt) {
    PasswordResetToken token = new PasswordResetToken();
    token.setUser(user);
    token.setTokenHash("hashed-reset-token");
    token.setExpiresAt(expiresAt);
    return token;
  }

  private User user() {
    User user = new User();
    user.setId(5L);
    user.setFullName("Customer");
    user.setEmail("customer@example.com");
    user.setPasswordHash("old-hash");
    user.setRole(Role.CUSTOMER);
    user.setEmailVerified(true);
    return user;
  }
}
