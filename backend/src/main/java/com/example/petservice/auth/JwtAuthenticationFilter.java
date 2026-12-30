package com.example.petservice.auth;

import com.example.petservice.auth.token.RefreshTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.OffsetDateTime;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
  private final JwtService jwtService;
  private final AuthUserDetailsService userDetailsService;
  private final RefreshTokenRepository refreshTokens;

  public JwtAuthenticationFilter(
      JwtService jwtService,
      AuthUserDetailsService userDetailsService,
      RefreshTokenRepository refreshTokens
  ) {
    this.jwtService = jwtService;
    this.userDetailsService = userDetailsService;
    this.refreshTokens = refreshTokens;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request,
      HttpServletResponse response,
      FilterChain filterChain
  ) throws ServletException, IOException {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header == null || !header.startsWith("Bearer ")) {
      filterChain.doFilter(request, response);
      return;
    }

    try {
      Claims claims = jwtService.parse(header.substring(7));
      String email = claims.getSubject();
      Long userId = jwtService.userId(claims);
      Long sessionId = jwtService.sessionId(claims);
      if (email != null
          && userId != null
          && sessionId != null
          && refreshTokens.existsByIdAndUserIdAndRevokedAtIsNullAndExpiresAtAfter(
              sessionId,
              userId,
              OffsetDateTime.now()
          )
          && SecurityContextHolder.getContext().getAuthentication() == null) {
        AuthUserDetails details = (AuthUserDetails) userDetailsService.loadUserByUsername(email);
        if (details.isEnabled()) {
          UsernamePasswordAuthenticationToken authentication =
              new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
          authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
          SecurityContextHolder.getContext().setAuthentication(authentication);
        }
      }
    } catch (JwtException | IllegalArgumentException | AuthenticationException ignored) {
      SecurityContextHolder.clearContext();
    }

    filterChain.doFilter(request, response);
  }
}
