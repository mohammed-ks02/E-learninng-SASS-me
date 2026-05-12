package com.school.tenant.api;

import com.school.tenant.service.TenantAdministrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/tenants")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Tenants", description = "Tenant management")
public class TenantController {
  private final TenantAdministrationService tenantAdministrationService;

  public TenantController(TenantAdministrationService tenantAdministrationService) {
    this.tenantAdministrationService = tenantAdministrationService;
  }

  @PostMapping
  @Operation(summary = "Create tenant")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Tenant created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<TenantResponse> createTenant(@Valid @RequestBody CreateTenantRequest request) {
    TenantResponse response = tenantAdministrationService.createTenant(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Get tenant")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Tenant returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Tenant not found")
  })
  public TenantResponse getTenant(@PathVariable String id) {
    return tenantAdministrationService.getTenant(id);
  }

  @PatchMapping("/{id}/status")
  @Operation(summary = "Update tenant status")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Tenant status updated"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public TenantResponse updateStatus(
      @PathVariable String id,
      @Valid @RequestBody UpdateTenantStatusRequest request
  ) {
    return tenantAdministrationService.updateStatus(id, request);
  }
}
