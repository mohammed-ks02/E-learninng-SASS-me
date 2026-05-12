package com.school.core.util;

public record Metadata(String version, String requestId, String correlationId) {
  public Metadata {
    version = normalize(version);
    requestId = normalize(requestId);
    correlationId = normalize(correlationId);
  }

  private static String normalize(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
