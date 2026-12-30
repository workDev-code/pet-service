package com.example.petservice.auth;

import com.example.petservice.common.BusinessException;
import org.springframework.http.HttpStatus;

public class InvalidRefreshTokenException extends BusinessException {
  public InvalidRefreshTokenException(String message) {
    this("INVALID_REFRESH_TOKEN", message);
  }

  public InvalidRefreshTokenException(String code, String message) {
    super(HttpStatus.UNAUTHORIZED, code, message);
  }
}
