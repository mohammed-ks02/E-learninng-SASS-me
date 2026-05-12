package com.school.web;

public record AuditEntry(
    String tenantId,
    String actorId,
    String actorRole,
    String action,
    String entityType,
    String entityId,
    Object beforeState,
    Object afterState,
    String correlationId,
    String serviceName
) {
}
