package com.school.tenant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TenantSettingEntryRequest(
    @NotBlank(message = "key is required")
    @Size(max = 100, message = "key must not exceed 100 characters")
    String key,
    @Size(max = 4000, message = "value must not exceed 4000 characters")
    String value
) {
}
