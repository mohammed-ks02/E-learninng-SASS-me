package com.school.core.value;

import java.util.regex.Pattern;

public record Email(String value) {
  private static final Pattern SIMPLE_PATTERN =
      Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  public Email {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("email is required");
    }
    value = value.trim();
    if (!SIMPLE_PATTERN.matcher(value).matches()) {
      throw new IllegalArgumentException("invalid email format");
    }
  }

  public static Email of(String value) {
    return new Email(value);
  }

  public String asString() {
    return value;
  }
}
