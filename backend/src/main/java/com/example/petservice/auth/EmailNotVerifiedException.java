package com.example.petservice.auth;

import com.example.petservice.common.BusinessException;
import org.springframework.http.HttpStatus;

public class EmailNotVerifiedException extends BusinessException {
  public EmailNotVerifiedException() {
    super(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Email is not verified");
  }
}
