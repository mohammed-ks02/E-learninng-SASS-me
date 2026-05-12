package com.school.tenant.api;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.tenant.repository.TenantRepository;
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
public class InternalTenantStatusController {
  private final TenantRepository tenantRepository;

  public InternalTenantStatusController(TenantRepository tenantRepository) {
    this.tenantRepository = tenantRepository;
  }

  @GetMapping("/{tenantId}/status")
  @Operation(summary = "Get tenant status")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Tenant status returned"),
      @ApiResponse(responseCode = "403", description = "Internal secret required"),
      @ApiResponse(responseCode = "404", description = "Tenant not found")
  })
  public TenantStatusResponse getStatus(
      Authentication auth,
      @PathVariable String tenantId
  ) {
    String authenticatedTenantId = InternalTenantClaimResolver.resolveInternalTenant(auth, tenantId);
    return tenantRepository.findById(authenticatedTenantId)
        .map(tenant -> new TenantStatusResponse(tenant.getId(), tenant.getStatus()))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Tenant not found"));
  }

  public record TenantStatusResponse(String tenantId, String status) {
  }
}
