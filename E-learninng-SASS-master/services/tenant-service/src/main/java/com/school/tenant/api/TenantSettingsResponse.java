package com.school.tenant.api;

import com.school.tenant.domain.TenantSettings;
import java.util.List;

public record TenantSettingsResponse(String tenantId, List<TenantSettingResponse> settings) {
  public static TenantSettingsResponse from(String tenantId, List<TenantSettings> settings) {
    return new TenantSettingsResponse(
        tenantId,
        settings.stream().map(TenantSettingResponse::from).toList()
    );
  }
}
