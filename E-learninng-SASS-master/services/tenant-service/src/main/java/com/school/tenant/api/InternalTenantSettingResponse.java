package com.school.tenant.api;

public record InternalTenantSettingResponse(
    String tenantId,
    String key,
    String value
) {
}
