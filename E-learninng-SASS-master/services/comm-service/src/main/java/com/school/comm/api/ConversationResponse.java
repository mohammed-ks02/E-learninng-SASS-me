package com.school.comm.api;

import com.school.comm.domain.Conversation;
import java.time.Instant;

public record ConversationResponse(
    String id,
    String tenantId,
    String parentId,
    String teacherId,
    String studentId,
    String subject,
    Instant lastMessageAt,
    Instant createdAt
) {
  public static ConversationResponse from(Conversation conversation) {
    return new ConversationResponse(
        conversation.getId(),
        conversation.getTenantId(),
        conversation.getParentId(),
        conversation.getTeacherId(),
        conversation.getStudentId(),
        conversation.getSubject(),
        conversation.getLastMessageAt(),
        conversation.getCreatedAt()
    );
  }
}
