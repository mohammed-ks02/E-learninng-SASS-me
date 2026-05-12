package com.school.tenant.api;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.tenant.service.TenantAdministrationService;
import com.school.web.InternalTenantClaimResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/tenants")
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@Tag(name = "Internal Tenants", description = "Internal tenant lookups for trusted services")
public class InternalTenantSettingsController {
  private final TenantAdministrationService tenantAdministrationService;

  public InternalTenantSettingsController(TenantAdministrationService tenantAdministrationService) {
    this.tenantAdministrationService = tenantAdministrationService;
  }

  @GetMapping("/{tenantId}/settings/{key}")
  @Operation(summary = "Get tenant setting value")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Setting returned"),
      @ApiResponse(responseCode = "403", description = "Internal secret required"),
      @ApiResponse(responseCode = "404", description = "Tenant setting not found")
  })
  public InternalTenantSettingResponse getSettingValue(
      Authentication auth,
      @PathVariable String tenantId,
      @PathVariable String key
  ) {
    String authenticatedTenantId = InternalTenantClaimResolver.resolveInternalTenant(auth, tenantId);
    String value = tenantAdministrationService.findSettingValue(authenticatedTenantId, key)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Tenant setting not found"));
    return new InternalTenantSettingResponse(authenticatedTenantId, key, value);
  }
}
