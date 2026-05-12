package com.school.core.error;

import java.util.List;
import java.util.Objects;

public class DomainException extends RuntimeException {
  private final ErrorCode code;
  private final List<ValidationError> validationErrors;

  public DomainException(ErrorCode code, String message) {
    this(code, message, List.of(), null);
  }

  public DomainException(ErrorCode code, String message, Throwable cause) {
    this(code, message, List.of(), cause);
  }

  public DomainException(ErrorCode code, String message, List<ValidationError> validationErrors) {
    this(code, message, validationErrors, null);
  }

  public DomainException(
      ErrorCode code,
      String message,
      List<ValidationError> validationErrors,
      Throwable cause
  ) {
    super(message, cause);
    this.code = Objects.requireNonNull(code, "code");
    this.validationErrors = validationErrors == null ? List.of() : List.copyOf(validationErrors);
  }

  public ErrorCode getCode() {
    return code;
  }

  public List<ValidationError> getValidationErrors() {
    return validationErrors;
  }
}