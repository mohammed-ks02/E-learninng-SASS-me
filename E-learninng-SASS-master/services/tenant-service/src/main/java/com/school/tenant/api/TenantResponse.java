package com.school.tenant.api;

import com.school.tenant.domain.Tenant;
import java.time.Instant;

public record TenantResponse(
    String id,
    String name,
    String slug,
    String status,
    String plan,
    String contactEmail,
    Instant createdAt,
    Instant updatedAt
) {
  public static TenantResponse from(Tenant tenant) {
    return new TenantResponse(
        tenant.getId(),
        tenant.getName(),
        tenant.getSlug(),
        tenant.getStatus(),
        tenant.getPlan(),
        tenant.getContactEmail(),
        tenant.getCreatedAt(),
        tenant.getUpdatedAt()
    );
  }
}
