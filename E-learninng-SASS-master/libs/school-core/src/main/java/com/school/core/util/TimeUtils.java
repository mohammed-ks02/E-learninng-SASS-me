package com.school.core.util;

import java.time.Instant;
import java.time.format.DateTimeParseException;

public final class TimeUtils {
  private TimeUtils() {}

  public static Instant parseInstant(String value) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("instant is required");
    }
    String trimmed = value.trim();
    try {
      return Instant.parse(trimmed);
    } catch (DateTimeParseException ignored) {
      // fallback below
    }
    if (trimmed.matches("^\\d+$")) {
      long numeric = Long.parseLong(trimmed);
      if (trimmed.length() <= 10) {
        return Instant.ofEpochSecond(numeric);
      }
      return Instant.ofEpochMilli(numeric);
    }
    throw new IllegalArgumentException("invalid instant format: " + value);
  }

  public static Instant parseInstantOrNull(String value) {
    try {
      return parseInstant(value);
    } catch (RuntimeException ex) {
      return null;
    }
  }
}
