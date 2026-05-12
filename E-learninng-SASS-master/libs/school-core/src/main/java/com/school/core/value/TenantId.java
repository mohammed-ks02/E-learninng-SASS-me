package com.school.core.value;

public record TenantId(String value) {
  public TenantId {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("tenantId is required");
    }
    value = value.trim();
  }

  public static TenantId of(String value) {
    return new TenantId(value);
  }

  public String asString() {
    return value;
  }
}