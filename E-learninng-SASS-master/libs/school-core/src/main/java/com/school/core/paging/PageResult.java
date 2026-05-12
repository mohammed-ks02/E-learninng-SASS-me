package com.school.core.paging;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record PageResult<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    int totalPages
) {
  public PageResult {
    if (page < 0) {
      throw new IllegalArgumentException("page must be >= 0");
    }
    if (size <= 0) {
      throw new IllegalArgumentException("size must be > 0");
    }
    if (totalElements < 0) {
      throw new IllegalArgumentException("totalElements must be >= 0");
    }
    if (totalPages < 0) {
      throw new IllegalArgumentException("totalPages must be >= 0");
    }
    content = content == null ? List.of() : List.copyOf(content);
  }

  public static <T> PageResult<T> empty(int page, int size) {
    return new PageResult<>(List.of(), page, size, 0, 0);
  }

  public static <E, T> PageResult<T> from(Page<E> page, Function<E, T> mapper) {
    return new PageResult<>(
        page.getContent().stream().map(mapper).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages()
    );
  }

  public boolean isEmpty() {
    return content.isEmpty();
  }
}
