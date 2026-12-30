package com.example.petservice.auth.token;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
  Optional<RefreshToken> findByTokenHash(String tokenHash);

  boolean existsByIdAndUserIdAndRevokedAtIsNullAndExpiresAtAfter(
      Long id,
      Long userId,
      OffsetDateTime now
  );

  List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId);

  @Modifying
  @Query("update RefreshToken t set t.revokedAt = :now where t.user.id = :userId and t.revokedAt is null")
  int revokeAllByUserId(@Param("userId") Long userId, @Param("now") OffsetDateTime now);
}
