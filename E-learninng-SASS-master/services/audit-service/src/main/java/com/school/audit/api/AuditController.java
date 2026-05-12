package com.school.audit.api;

import com.school.audit.service.AuditLogService;
import com.school.core.paging.PageResult;
import com.school.web.InternalTenantClaimResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@Tag(name = "Audit Logs", description = "Audit log ingestion and search")
public class AuditController {
  private final AuditLogService auditLogService;

  public AuditController(AuditLogService auditLogService) {
    this.auditLogService = auditLogService;
  }

  @PostMapping("/internal/audit-logs")
  @Operation(summary = "Create internal audit log")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Audit log created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Internal secret required")
  })
  public ResponseEntity<AuditLogResponse> createInternal(
      @Valid @RequestBody InternalAuditLogRequest request,
      HttpServletRequest httpServletRequest,
      Authentication authentication
  ) {
    InternalAuditLogRequest securedRequest = request;
    if (authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
      String tenantId = InternalTenantClaimResolver.requireMatchingTenant(jwtAuthenticationToken, request.tenantId());
      securedRequest = new InternalAuditLogRequest(
          tenantId,
          request.actorId(),
          request.actorRole(),
          request.action(),
          request.entityType(),
          request.entityId(),
          request.beforeState(),
          request.afterState(),
          request.correlationId(),
          request.serviceName()
      );
    }
    return ResponseEntity.ok(auditLogService.createInternal(securedRequest, httpServletRequest.getRemoteAddr()));
  }

  @GetMapping("/audit-logs")
  @PreAuthorize("hasAnyRole('SUPER_ADMIN','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Search audit logs")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Audit logs returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<AuditLogResponse> search(
      @RequestParam(required = false) String tenantId,
      @RequestParam(required = false) String actorId,
      @RequestParam(required = false) String action,
      @RequestParam(required = false) String entityType,
      @RequestParam(required = false) String entityId,
      @RequestParam(required = false) String correlationId,
      @RequestParam(required = false) java.time.Instant from,
      @RequestParam(required = false) java.time.Instant to,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return auditLogService.search(tenantId, actorId, action, entityType, entityId, correlationId, from, to, page, size);
  }

  @GetMapping("/audit-logs/by-correlation/{correlationId}")
  @PreAuthorize("hasAnyRole('SUPER_ADMIN','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Get audit timeline by correlation")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Audit timeline returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<AuditLogResponse> byCorrelation(
      @PathVariable String correlationId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return auditLogService.timelineByCorrelation(correlationId, page, size);
  }
}
