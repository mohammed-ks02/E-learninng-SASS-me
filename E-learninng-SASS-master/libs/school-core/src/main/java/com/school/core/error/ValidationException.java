package com.school.core.error;

import java.util.List;

public class ValidationException extends DomainException {
  public ValidationException(String message, List<ValidationError> validationErrors) {
    super(ErrorCode.VALIDATION_ERROR, message, validationErrors);
  }

  public ValidationException(String message, ValidationError validationError) {
    super(ErrorCode.VALIDATION_ERROR, message, List.of(validationError));
  }
}