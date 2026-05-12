package com.school.tenant.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record UpsertTenantSettingsRequest(
    @NotEmpty(message = "settings must contain at least one item") List<@Valid TenantSettingEntryRequest> settings
) {
}
