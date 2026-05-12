package com.school.tenant.api;

import com.school.tenant.service.TenantAdministrationService;
import com.school.tenant.service.TenantContextGuard;
import com.school.core.paging.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tenants")
@PreAuthorize("hasRole('SCHOOL_ADMIN')")
@Tag(name = "Tenant Settings", description = "Tenant settings management")
public class TenantSettingsController {
  private final TenantAdministrationService tenantAdministrationService;
  private final TenantContextGuard tenantContextGuard;

  public TenantSettingsController(
      TenantAdministrationService tenantAdministrationService,
      TenantContextGuard tenantContextGuard
  ) {
    this.tenantAdministrationService = tenantAdministrationService;
    this.tenantContextGuard = tenantContextGuard;
  }

  @GetMapping("/{id}/settings")
  @Operation(summary = "Get tenant settings")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Settings returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Tenant not found")
  })
  public PageResult<TenantSettingResponse> getSettings(
      @PathVariable String id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    tenantContextGuard.requireTenant(id);
    return tenantAdministrationService.listSettings(tenantContextGuard.currentTenantId(), page, size);
  }

  @PutMapping("/{id}/settings")
  @Operation(summary = "Upsert tenant settings")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Settings updated"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public TenantSettingsResponse upsertSettings(
      @PathVariable String id,
      @Valid @RequestBody UpsertTenantSettingsRequest request
  ) {
    tenantContextGuard.requireTenant(id);
    return tenantAdministrationService.upsertSettings(tenantContextGuard.currentTenantId(), request);
  }
}
