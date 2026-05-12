package com.school.web;

import java.util.Optional;

// ThreadLocal holder pour le tenant courant — alimenté par RequestContextFilter
public final class TenantContextHolder {
  private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

  private TenantContextHolder() {}

  public static Optional<String> get() {
    return Optional.ofNullable(HOLDER.get());
  }

  public static String getOrThrow() {
    return get().orElseThrow(() -> new IllegalStateException(
        "No tenant in context — request not processed by RequestContextFilter"
    ));
  }

  public static void set(String tenantId) {
    HOLDER.set(tenantId);
  }

  public static void clear() {
    HOLDER.remove();
  }
}
