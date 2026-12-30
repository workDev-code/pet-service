package com.example.petservice.auth;

import com.example.petservice.common.BusinessException;
import org.springframework.http.HttpStatus;

public class InvalidPasswordResetTokenException extends BusinessException {
  public InvalidPasswordResetTokenException() {
    super(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", "Password reset link is invalid or expired");
  }
}
