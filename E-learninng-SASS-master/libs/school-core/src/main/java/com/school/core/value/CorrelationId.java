package com.school.core.value;

public record CorrelationId(String value) {
  public CorrelationId {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("correlationId is required");
    }
    value = value.trim();
  }

  public static CorrelationId of(String value) {
    return new CorrelationId(value);
  }

  public String asString() {
    return value;
  }
}