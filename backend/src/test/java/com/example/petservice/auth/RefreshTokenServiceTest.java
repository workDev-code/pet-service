package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.token.RefreshToken;
import com.example.petservice.auth.token.RefreshTokenRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {
  @Mock
  private RefreshTokenRepository refreshTokens;

  private final AuthTokenService tokenService = new AuthTokenService();
  private final AuthProperties properties = new AuthProperties();

  private RefreshTokenService service() {
    return new RefreshTokenService(refreshTokens, tokenService, properties);
  }

  @Test
  void issueStoresOnlyHashedTokenAndReturnsRawToken() {
    User user = user();
    when(refreshTokens.saveAndFlush(any(RefreshToken.class))).thenAnswer(invocation -> {
      RefreshToken token = invocation.getArgument(0);
      token.setId(7L);
      return token;
    });

    RefreshTokenService.IssuedToken issued = service().issue(user);

    assertEquals(7L, issued.id());
    assertFalse(issued.rawToken().isBlank());
    ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
    verify(refreshTokens).saveAndFlush(captor.capture());
    assertNotEquals(issued.rawToken(), captor.getValue().getTokenHash());
    assertEquals(tokenService.hash(issued.rawToken()), captor.getValue().getTokenHash());
    assertEquals(user, captor.getValue().getUser());
  }

  @Test
  void rotateRevokesOldTokenAndReturnsUser() {
    RefreshToken token = token("raw-token", OffsetDateTime.now().plusHours(1));
    when(refreshTokens.findByTokenHash(tokenService.hash("raw-token"))).thenReturn(Optional.of(token));

    RefreshTokenService.Rotation rotation = service().rotate("raw-token");

    assertEquals(9L, rotation.userId());
    assertNotNull(token.getRevokedAt());
    assertNotNull(token.getLastUsedAt());
    verify(refreshTokens).save(token);
  }

  @Test
  void reuseOfRevokedTokenRevokesAllSessions() {
    RefreshToken token = token("raw-token", OffsetDateTime.now().plusHours(1));
    token.setRevokedAt(OffsetDateTime.now().minusMinutes(1));
    when(refreshTokens.findByTokenHash(tokenService.hash("raw-token"))).thenReturn(Optional.of(token));

    InvalidRefreshTokenException ex = assertThrows(
        InvalidRefreshTokenException.class,
        () -> service().rotate("raw-token")
    );

    assertEquals("INVALID_REFRESH_TOKEN", ex.getCode());
    verify(refreshTokens).revokeAllByUserId(eq(9L), any(OffsetDateTime.class));
  }

  @Test
  void rotateRejectsExpiredToken() {
    RefreshToken token = token("raw-token", OffsetDateTime.now().minusSeconds(1));
    when(refreshTokens.findByTokenHash(tokenService.hash("raw-token"))).thenReturn(Optional.of(token));

    InvalidRefreshTokenException ex = assertThrows(
        InvalidRefreshTokenException.class,
        () -> service().rotate("raw-token")
    );

    assertEquals("REFRESH_TOKEN_EXPIRED", ex.getCode());
  }

  @Test
  void logoutRevokesMatchingTokenIdempotently() {
    RefreshToken token = token("raw-token", OffsetDateTime.now().plusHours(1));
    when(refreshTokens.findByTokenHash(tokenService.hash("raw-token"))).thenReturn(Optional.of(token));

    service().revoke("raw-token");
    service().revoke("raw-token");

    assertNotNull(token.getRevokedAt());
    verify(refreshTokens).save(token);
  }

  @Test
  void logoutAllRevokesEveryActiveSession() {
    service().revokeAll(9L);

    verify(refreshTokens).revokeAllByUserId(eq(9L), any(OffsetDateTime.class));
  }

  private RefreshToken token(String rawToken, OffsetDateTime expiresAt) {
    RefreshToken token = new RefreshToken();
    token.setId(1L);
    token.setUser(user());
    token.setTokenHash(tokenService.hash(rawToken));
    token.setExpiresAt(expiresAt);
    return token;
  }

  private User user() {
    User user = new User();
    user.setId(9L);
    user.setFullName("Customer");
    user.setEmail("customer@example.com");
    user.setRole(Role.CUSTOMER);
    return user;
  }
}
