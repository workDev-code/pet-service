package com.example.petservice.auth;

import com.example.petservice.common.BusinessException;
import org.springframework.http.HttpStatus;

public class InvalidEmailVerificationException extends BusinessException {
  public InvalidEmailVerificationException() {
    super(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", "Email verification link is invalid or expired");
  }
}
