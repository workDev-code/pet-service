package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.token.RefreshTokenRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {
  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void authenticatesWhenAccessTokenSessionIsActive() throws Exception {
    JwtService jwtService = mock(JwtService.class);
    AuthUserDetailsService userDetailsService = mock(AuthUserDetailsService.class);
    RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    Claims claims = mock(Claims.class);
    when(jwtService.parse("access-token")).thenReturn(claims);
    when(claims.getSubject()).thenReturn("customer@example.com");
    when(jwtService.userId(claims)).thenReturn(12L);
    when(jwtService.sessionId(claims)).thenReturn(55L);
    when(refreshTokens.existsByIdAndUserIdAndRevokedAtIsNullAndExpiresAtAfter(
        eq(55L), eq(12L), any(OffsetDateTime.class)
    )).thenReturn(true);
    when(userDetailsService.loadUserByUsername("customer@example.com"))
        .thenReturn(new AuthUserDetails(verifiedUser()));

    JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
        jwtService, userDetailsService, refreshTokens
    );
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer access-token");
    AtomicBoolean chainCalled = new AtomicBoolean(false);
    FilterChain chain = (req, res) -> chainCalled.set(true);

    filter.doFilter(request, new MockHttpServletResponse(), chain);

    assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    org.junit.jupiter.api.Assertions.assertTrue(chainCalled.get());
  }

  @Test
  void rejectsAccessTokenAfterSessionIsRevoked() throws Exception {
    JwtService jwtService = mock(JwtService.class);
    AuthUserDetailsService userDetailsService = mock(AuthUserDetailsService.class);
    RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    Claims claims = mock(Claims.class);
    when(jwtService.parse("access-token")).thenReturn(claims);
    when(claims.getSubject()).thenReturn("customer@example.com");
    when(jwtService.userId(claims)).thenReturn(12L);
    when(jwtService.sessionId(claims)).thenReturn(55L);
    when(refreshTokens.existsByIdAndUserIdAndRevokedAtIsNullAndExpiresAtAfter(
        eq(55L), eq(12L), any(OffsetDateTime.class)
    )).thenReturn(false);

    JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
        jwtService, userDetailsService, refreshTokens
    );
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer access-token");

    filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {});

    assertNull(SecurityContextHolder.getContext().getAuthentication());
  }

  private User verifiedUser() {
    User user = new User();
    user.setId(12L);
    user.setFullName("Customer");
    user.setEmail("customer@example.com");
    user.setRole(Role.CUSTOMER);
    user.setEmailVerified(true);
    return user;
  }
}
