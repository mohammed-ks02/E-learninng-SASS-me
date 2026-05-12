package com.school.audit.api;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InternalAuditLogRequest(
    @NotBlank(message = "tenantId is required")
    @Size(max = 26, message = "tenantId must not exceed 26 characters")
    String tenantId,
    @NotBlank(message = "actorId is required")
    @Size(max = 100, message = "actorId must not exceed 100 characters")
    String actorId,
    @Size(max = 20, message = "actorRole must not exceed 20 characters")
    String actorRole,
    @NotBlank(message = "action is required")
    @Size(max = 100, message = "action must not exceed 100 characters")
    String action,
    @NotBlank(message = "entityType is required")
    @Size(max = 50, message = "entityType must not exceed 50 characters")
    String entityType,
    @Size(max = 26, message = "entityId must not exceed 26 characters")
    String entityId,
    JsonNode beforeState,
    JsonNode afterState,
    @NotBlank(message = "correlationId is required")
    @Size(max = 26, message = "correlationId must not exceed 26 characters")
    String correlationId,
    @Size(max = 50, message = "serviceName must not exceed 50 characters")
    String serviceName
) {
}
