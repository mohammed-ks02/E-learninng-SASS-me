package com.school.comm.api;

import com.school.comm.domain.Message;
import java.time.Instant;

public record MessageResponse(
    String id,
    String tenantId,
    String conversationId,
    String senderId,
    String senderRole,
    String body,
    String mediaId,
    Instant readAt,
    Instant createdAt
) {
  public static MessageResponse from(Message message) {
    return new MessageResponse(
        message.getId(),
        message.getTenantId(),
        message.getConversationId(),
        message.getSenderId(),
        message.getSenderRole(),
        message.getBody(),
        message.getMediaId(),
        message.getReadAt(),
        message.getCreatedAt()
    );
  }
}
