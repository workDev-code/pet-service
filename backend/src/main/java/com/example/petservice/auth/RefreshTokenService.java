package com.example.petservice.auth;

import com.example.petservice.auth.token.RefreshToken;
import com.example.petservice.auth.token.RefreshTokenRepository;
import com.example.petservice.user.User;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {
  private final RefreshTokenRepository refreshTokens;
  private final AuthTokenService tokenService;
  private final AuthProperties properties;

  public RefreshTokenService(
      RefreshTokenRepository refreshTokens,
      AuthTokenService tokenService,
      AuthProperties properties
  ) {
    this.refreshTokens = refreshTokens;
    this.tokenService = tokenService;
    this.properties = properties;
  }

  @Transactional
  public IssuedToken issue(User user) {
    String rawToken = tokenService.generate();
    RefreshToken token = new RefreshToken();
    token.setUser(user);
    token.setTokenHash(tokenService.hash(rawToken));
    token.setExpiresAt(OffsetDateTime.now().plusDays(properties.getRefreshTokenDays()));
    refreshTokens.saveAndFlush(token);
    return new IssuedToken(token.getId(), rawToken);
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = InvalidRefreshTokenException.class)
  public Rotation rotate(String rawToken) {
    OffsetDateTime now = OffsetDateTime.now();
    RefreshToken token = refreshTokens.findByTokenHash(tokenService.hash(rawToken))
        .orElseThrow(() -> new InvalidRefreshTokenException("Invalid refresh token"));
    Long userId = token.getUser().getId();

    if (token.getRevokedAt() != null) {
      refreshTokens.revokeAllByUserId(userId, now);
      throw new InvalidRefreshTokenException("Refresh token has already been used");
    }
    if (!token.getExpiresAt().isAfter(now)) {
      throw new InvalidRefreshTokenException("REFRESH_TOKEN_EXPIRED", "Refresh token has expired");
    }

    token.setRevokedAt(now);
    token.setLastUsedAt(now);
    refreshTokens.save(token);
    return new Rotation(userId);
  }

  @Transactional
  public void revoke(String rawToken) {
    refreshTokens.findByTokenHash(tokenService.hash(rawToken)).ifPresent(token -> {
      if (token.getRevokedAt() == null) {
        token.setRevokedAt(OffsetDateTime.now());
        refreshTokens.save(token);
      }
    });
  }

  @Transactional
  public void revokeAll(Long userId) {
    refreshTokens.revokeAllByUserId(userId, OffsetDateTime.now());
  }

  public record IssuedToken(Long id, String rawToken) {}

  public record Rotation(Long userId) {}
}
