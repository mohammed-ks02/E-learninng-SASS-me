package com.school.audit.api;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record AuditLogResponse(
    String id,
    String tenantId,
    String actorId,
    String actorRole,
    String action,
    String entityType,
    String entityId,
    JsonNode beforeState,
    JsonNode afterState,
    String correlationId,
    String ipAddress,
    Instant occurredAt,
    String serviceName
) {
}
