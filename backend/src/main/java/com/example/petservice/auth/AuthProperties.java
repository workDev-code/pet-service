package com.example.petservice.auth;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {
  private String publicBaseUrl = "http://localhost:8081";
  private boolean requireEmailVerification = true;
  private long emailVerificationTtlHours = 24;
  private long passwordResetTtlMinutes = 30;
  private long refreshTokenDays = 14;
  private String mailFrom = "no-reply@petservice.local";
}
