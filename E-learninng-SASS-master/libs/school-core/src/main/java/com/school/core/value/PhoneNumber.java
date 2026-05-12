package com.school.core.value;

import java.util.regex.Pattern;

public record PhoneNumber(String value) {
  private static final Pattern SIMPLE_PATTERN =
      Pattern.compile("^[+]?[-0-9()\\s]{6,}$");

  public PhoneNumber {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("phoneNumber is required");
    }
    value = value.trim();
    if (!SIMPLE_PATTERN.matcher(value).matches()) {
      throw new IllegalArgumentException("invalid phone number format");
    }
    String digits = value.replaceAll("[^0-9]", "");
    if (digits.length() < 6 || digits.length() > 20) {
      throw new IllegalArgumentException("invalid phone number length");
    }
  }

  public static PhoneNumber of(String value) {
    return new PhoneNumber(value);
  }

  public String asString() {
    return value;
  }
}
