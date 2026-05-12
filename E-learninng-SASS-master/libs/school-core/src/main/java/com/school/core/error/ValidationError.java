package com.school.core.error;

public record ValidationError(String field, String message) {
  public ValidationError {
    if (message == null || message.isBlank()) {
      throw new IllegalArgumentException("message is required");
    }
    if (field != null) {
      field = field.trim();
      if (field.isEmpty()) {
        field = null;
      }
    }
    message = message.trim();
  }

  public static ValidationError of(String field, String message) {
    return new ValidationError(field, message);
  }
}