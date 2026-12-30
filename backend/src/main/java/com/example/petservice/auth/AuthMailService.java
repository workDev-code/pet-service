package com.example.petservice.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class AuthMailService {
  private static final Logger log = LoggerFactory.getLogger(AuthMailService.class);

  private final ObjectProvider<JavaMailSender> mailSenderProvider;
  private final String mailHost;
  private final String from;
  private final String publicBaseUrl;

  public AuthMailService(
      ObjectProvider<JavaMailSender> mailSenderProvider,
      AuthProperties properties,
      Environment environment,
      @Value("${spring.mail.host:}") String mailHost,
      @Value("${spring.mail.username:}") String mailUsername
  ) {
    if (mailHost.isBlank() && environment.acceptsProfiles(Profiles.of("prod"))) {
      throw new IllegalStateException("MAIL_HOST is required when the prod profile is active");
    }
    this.mailSenderProvider = mailSenderProvider;
    this.mailHost = mailHost;
    this.from = mailUsername.isBlank() ? properties.getMailFrom() : mailUsername;
    this.publicBaseUrl = stripTrailingSlash(properties.getPublicBaseUrl());
  }

  public void sendVerificationEmail(String email, String rawToken) {
    String link = publicBaseUrl + "/verify-email?token=" + rawToken;
    String body = """
        Welcome to Pet Service!

        Please verify your email address by opening this link:
        %s

        This link expires soon. If you did not create an account, you can ignore this email.
        """.formatted(link);
    send(email, "Verify your Pet Service email", body, "email verification", link);
  }

  public void sendPasswordResetEmail(String email, String rawToken) {
    String link = publicBaseUrl + "/reset-password?token=" + rawToken;
    String body = """
        We received a request to reset your Pet Service password.

        Open this link to choose a new password:
        %s

        If you did not request a password reset, you can ignore this email.
        """.formatted(link);
    send(email, "Reset your Pet Service password", body, "password reset", link);
  }

  private void send(String email, String subject, String body, String kind, String link) {
    JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
    if (mailHost == null || mailHost.isBlank() || mailSender == null) {
      log.warn("SMTP is not configured; logging {} link for {}: {}", kind, email, link);
      return;
    }

    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(from);
    message.setTo(email);
    message.setSubject(subject);
    message.setText(body);
    try {
      mailSender.send(message);
    } catch (MailException ex) {
      log.error("Could not send {} email to {}", kind, email, ex);
    }
  }

  private String stripTrailingSlash(String value) {
    if (value == null) {
      return "";
    }
    return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
  }
}
