package com.school.comm.api;

import com.school.comm.domain.Notification;
import java.time.Instant;

public record NotificationResponse(
    String id,
    String tenantId,
    String recipientId,
    String type,
    String title,
    String body,
    String entityType,
    String entityId,
    Instant readAt,
    Instant createdAt
) {
  public static NotificationResponse from(Notification notification) {
    return new NotificationResponse(
        notification.getId(),
        notification.getTenantId(),
        notification.getRecipientId(),
        notification.getType(),
        notification.getTitle(),
        notification.getBody(),
        notification.getEntityType(),
        notification.getEntityId(),
        notification.getReadAt(),
        notification.getCreatedAt()
    );
  }
}
