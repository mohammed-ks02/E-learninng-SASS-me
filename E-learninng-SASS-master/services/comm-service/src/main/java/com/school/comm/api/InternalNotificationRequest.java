package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InternalNotificationRequest(
    @NotBlank(message = "tenantId is required")
    @Size(max = 26, message = "tenantId must not exceed 26 characters")
    String tenantId,
    @NotBlank(message = "recipientId is required")
    @Size(max = 100, message = "recipientId must not exceed 100 characters")
    String recipientId,
    @NotBlank(message = "type is required")
    @Size(max = 50, message = "type must not exceed 50 characters")
    String type,
    @NotBlank(message = "title is required")
    @Size(max = 500, message = "title must not exceed 500 characters")
    String title,
    String body,
    @Size(max = 50, message = "entityType must not exceed 50 characters")
    String entityType,
    @Size(max = 26, message = "entityId must not exceed 26 characters")
    String entityId
) {
}
