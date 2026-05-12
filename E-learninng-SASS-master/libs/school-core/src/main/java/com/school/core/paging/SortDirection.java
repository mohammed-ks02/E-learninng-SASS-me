package com.school.core.paging;

public enum SortDirection {
  ASC,
  DESC;

  public static SortDirection from(String value) {
    if (value == null || value.isBlank()) {
      return ASC;
    }
    String normalized = value.trim().toUpperCase();
    return "DESC".equals(normalized) ? DESC : ASC;
  }
}
