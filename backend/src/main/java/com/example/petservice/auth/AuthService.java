package com.example.petservice.auth;

import com.example.petservice.auth.AuthDtos.AuthResponse;
import com.example.petservice.auth.AuthDtos.ForgotPasswordRequest;
import com.example.petservice.auth.AuthDtos.LoginRequest;
import com.example.petservice.auth.AuthDtos.MessageResponse;
import com.example.petservice.auth.AuthDtos.RefreshRequest;
import com.example.petservice.auth.AuthDtos.RegisterRequest;
import com.example.petservice.auth.AuthDtos.ResendVerificationRequest;
import com.example.petservice.auth.AuthDtos.ResetPasswordRequest;
import com.example.petservice.auth.AuthDtos.UserResponse;
import com.example.petservice.auth.AuthDtos.VerifyEmailRequest;
import com.example.petservice.auth.token.EmailVerificationToken;
import com.example.petservice.auth.token.EmailVerificationTokenRepository;
import com.example.petservice.auth.token.PasswordResetToken;
import com.example.petservice.auth.token.PasswordResetTokenRepository;
import com.example.petservice.common.BadRequestException;
import com.example.petservice.common.NotFoundException;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private static final String FORGOT_PASSWORD_MESSAGE =
      "If the email exists, a password reset link has been sent";
  private static final String RESEND_VERIFICATION_MESSAGE =
      "If the email exists and is not verified, a verification link has been sent";

  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;
  private final AuthTokenService tokenService;
  private final RefreshTokenService refreshTokenService;
  private final EmailVerificationTokenRepository verificationTokens;
  private final PasswordResetTokenRepository resetTokens;
  private final AuthMailService mailService;
  private final LoginRateLimiter loginRateLimiter;
  private final AuthProperties properties;

  public AuthService(
      UserRepository users,
      PasswordEncoder passwordEncoder,
      JwtService jwtService,
      AuthTokenService tokenService,
      RefreshTokenService refreshTokenService,
      EmailVerificationTokenRepository verificationTokens,
      PasswordResetTokenRepository resetTokens,
      AuthMailService mailService,
      LoginRateLimiter loginRateLimiter,
      AuthProperties properties
  ) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.jwtService = jwtService;
    this.tokenService = tokenService;
    this.refreshTokenService = refreshTokenService;
    this.verificationTokens = verificationTokens;
    this.resetTokens = resetTokens;
    this.mailService = mailService;
    this.loginRateLimiter = loginRateLimiter;
    this.properties = properties;
  }

  @Transactional
  public AuthResponse register(RegisterRequest request) {
    String email = normalizeEmail(request.email());
    if (users.existsByEmail(email)) {
      throw new BadRequestException("Email already registered");
    }

    User user = new User();
    user.setFullName(request.fullName().trim());
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(request.password()));
    user.setRole(Role.CUSTOMER);
    user.setEmailVerified(!properties.isRequireEmailVerification());
    users.save(user);

    if (properties.isRequireEmailVerification()) {
      sendVerificationEmail(user);
      return new AuthResponse(null, null, toResponse(user));
    }

    return createSession(user);
  }

  @Transactional
  public AuthResponse login(LoginRequest request, String clientIp) {
    String email = normalizeEmail(request.email());
    loginRateLimiter.checkAllowed(clientIp, email);

    User user = users.findByEmail(email).orElse(null);
    if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      loginRateLimiter.recordFailure(clientIp, email);
      throw new BadCredentialsException("Invalid email or password");
    }
    if (properties.isRequireEmailVerification() && !user.isEmailVerified()) {
      throw new EmailNotVerifiedException();
    }

    loginRateLimiter.reset(clientIp, email);
    return createSession(user);
  }

  @Transactional
  public AuthResponse refresh(RefreshRequest request) {
    RefreshTokenService.Rotation rotation = refreshTokenService.rotate(request.refreshToken());
    User user = users.findById(rotation.userId())
        .orElseThrow(() -> new InvalidRefreshTokenException("Invalid refresh token"));
    if (properties.isRequireEmailVerification() && !user.isEmailVerified()) {
      refreshTokenService.revokeAll(user.getId());
      throw new EmailNotVerifiedException();
    }
    return createSession(user);
  }

  @Transactional
  public void logout(String rawRefreshToken) {
    refreshTokenService.revoke(rawRefreshToken);
  }

  @Transactional
  public void logoutAll(CurrentUser currentUser) {
    refreshTokenService.revokeAll(currentUser.id());
  }

  @Transactional
  public MessageResponse forgotPassword(ForgotPasswordRequest request) {
    String email = normalizeEmail(request.email());
    users.findByEmail(email)
        .filter(User::isEmailVerified)
        .ifPresent(user -> {
          resetTokens.markAllUsedByUserId(user.getId(), OffsetDateTime.now());
          PasswordResetToken token = new PasswordResetToken();
          token.setUser(user);
          String rawToken = tokenService.generate();
          token.setTokenHash(tokenService.hash(rawToken));
          token.setExpiresAt(OffsetDateTime.now().plusMinutes(properties.getPasswordResetTtlMinutes()));
          resetTokens.saveAndFlush(token);
          mailService.sendPasswordResetEmail(user.getEmail(), rawToken);
        });
    return new MessageResponse(FORGOT_PASSWORD_MESSAGE);
  }

  @Transactional
  public MessageResponse resetPassword(ResetPasswordRequest request) {
    OffsetDateTime now = OffsetDateTime.now();
    PasswordResetToken token = resetTokens.findByTokenHash(tokenService.hash(request.token()))
        .orElseThrow(InvalidPasswordResetTokenException::new);
    if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
      throw new InvalidPasswordResetTokenException();
    }

    User user = users.findById(token.getUser().getId())
        .orElseThrow(InvalidPasswordResetTokenException::new);
    user.setPasswordHash(passwordEncoder.encode(request.password()));
    users.save(user);
    resetTokens.markAllUsedByUserId(user.getId(), now);
    refreshTokenService.revokeAll(user.getId());
    return new MessageResponse("Password has been reset. Please sign in again.");
  }

  @Transactional
  public MessageResponse verifyEmail(VerifyEmailRequest request) {
    OffsetDateTime now = OffsetDateTime.now();
    EmailVerificationToken token = verificationTokens.findByTokenHash(tokenService.hash(request.token()))
        .orElseThrow(InvalidEmailVerificationException::new);
    if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
      throw new InvalidEmailVerificationException();
    }

    User user = users.findById(token.getUser().getId())
        .orElseThrow(InvalidEmailVerificationException::new);
    user.setEmailVerified(true);
    users.save(user);
    verificationTokens.markAllUsedByUserId(user.getId(), now);
    return new MessageResponse("Email verified successfully");
  }

  @Transactional
  public MessageResponse resendVerification(ResendVerificationRequest request) {
    String email = normalizeEmail(request.email());
    users.findByEmail(email)
        .filter(user -> !user.isEmailVerified())
        .ifPresent(this::sendVerificationEmail);
    return new MessageResponse(RESEND_VERIFICATION_MESSAGE);
  }

  @Transactional(readOnly = true)
  public UserResponse me(CurrentUser currentUser) {
    User user = users.findById(currentUser.id()).orElseThrow(() -> new NotFoundException("User not found"));
    return toResponse(user);
  }

  private AuthResponse createSession(User user) {
    RefreshTokenService.IssuedToken refreshToken = refreshTokenService.issue(user);
    String accessToken = jwtService.generateToken(user, refreshToken.id());
    return new AuthResponse(accessToken, refreshToken.rawToken(), toResponse(user));
  }

  private void sendVerificationEmail(User user) {
    verificationTokens.markAllUsedByUserId(user.getId(), OffsetDateTime.now());
    EmailVerificationToken token = new EmailVerificationToken();
    token.setUser(user);
    String rawToken = tokenService.generate();
    token.setTokenHash(tokenService.hash(rawToken));
    token.setExpiresAt(OffsetDateTime.now().plusHours(properties.getEmailVerificationTtlHours()));
    verificationTokens.saveAndFlush(token);
    mailService.sendVerificationEmail(user.getEmail(), rawToken);
  }

  private String normalizeEmail(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private UserResponse toResponse(User user) {
    return new UserResponse(
        user.getId(),
        user.getFullName(),
        user.getEmail(),
        user.getRole(),
        user.isEmailVerified(),
        user.getCreatedAt()
    );
  }
}
