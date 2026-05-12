package com.school.core.paging;

public record SortInfo(String field, SortDirection direction) {
  public SortInfo {
    if (field == null || field.isBlank()) {
      throw new IllegalArgumentException("field is required");
    }
    field = field.trim();
    direction = direction == null ? SortDirection.ASC : direction;
  }
}
