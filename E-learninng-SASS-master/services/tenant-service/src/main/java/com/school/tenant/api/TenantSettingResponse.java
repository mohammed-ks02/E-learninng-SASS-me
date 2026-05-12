package com.school.tenant.api;

import com.school.tenant.domain.TenantSettings;
import java.time.Instant;

public record TenantSettingResponse(
    String id,
    String key,
    String value,
    Instant updatedAt
) {
  public static TenantSettingResponse from(TenantSettings settings) {
    return new TenantSettingResponse(
        settings.getId(),
        settings.getSettingKey(),
        settings.getValue(),
        settings.getUpdatedAt()
    );
  }
}
