package com.school.core.error;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record ApiError(
    ErrorCode code,
    String message,
    List<ValidationError> validationErrors,
    String correlationId,
    Instant timestamp
) {
  public ApiError {
    Objects.requireNonNull(code, "code");
    if (message == null || message.isBlank()) {
      message = code.name();
    } else {
      message = message.trim();
    }
    validationErrors = validationErrors == null ? List.of() : List.copyOf(validationErrors);
    if (timestamp == null) {
      timestamp = Instant.now();
    }
  }

  public static ApiError of(ErrorCode code, String message, String correlationId) {
    return new ApiError(code, message, List.of(), correlationId, Instant.now());
  }

  public static ApiError validation(String message, List<ValidationError> errors, String correlationId) {
    return new ApiError(ErrorCode.VALIDATION_ERROR, message, errors, correlationId, Instant.now());
  }

  public static ApiError from(DomainException ex, String correlationId) {
    return new ApiError(ex.getCode(), ex.getMessage(), ex.getValidationErrors(), correlationId, Instant.now());
  }
}