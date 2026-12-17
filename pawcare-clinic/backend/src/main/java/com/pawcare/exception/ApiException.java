package com.pawcare.exception;

import org.springframework.http.HttpStatus;

/** Domain/validation exception carrying an explicit HTTP status and error message. */
public class ApiException extends RuntimeException {

  private final HttpStatus status;

  public ApiException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
