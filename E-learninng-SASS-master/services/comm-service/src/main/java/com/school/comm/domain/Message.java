package com.school.comm.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "message")
public class Message {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "conversation_id", nullable = false, length = 26)
  private String conversationId;

  @Column(name = "sender_id", nullable = false, length = 100)
  private String senderId;

  @Column(name = "sender_role", nullable = false, length = 20)
  private String senderRole;

  @Column(nullable = false)
  private String body;

  @Column(name = "media_id", length = 26)
  private String mediaId;

  @Column(name = "read_at")
  private Instant readAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Message() {
  }

  private Message(
      String id,
      String tenantId,
      String conversationId,
      String senderId,
      String senderRole,
      String body,
      String mediaId
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.conversationId = requireText(conversationId, "conversationId", 26);
    this.senderId = requireText(senderId, "senderId", 100);
    this.senderRole = requireText(senderRole, "senderRole", 20);
    this.body = requireText(body, "body", Integer.MAX_VALUE);
    this.mediaId = trimToNull(mediaId, 26);
  }

  public static Message create(
      String tenantId,
      String conversationId,
      String senderId,
      String senderRole,
      String body,
      String mediaId
  ) {
    return new Message(IdGenerator.ulid(), tenantId, conversationId, senderId, senderRole, body, mediaId);
  }

  public boolean markRead() {
    if (readAt != null) {
      return false;
    }
    readAt = Instant.now();
    return true;
  }

  @PrePersist
  void onCreate() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getConversationId() {
    return conversationId;
  }

  public String getSenderId() {
    return senderId;
  }

  public String getSenderRole() {
    return senderRole;
  }

  public String getBody() {
    return body;
  }

  public String getMediaId() {
    return mediaId;
  }

  public Instant getReadAt() {
    return readAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    String normalized = trimToNull(value, maxLength);
    if (normalized == null) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    return normalized;
  }

  private static String trimToNull(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (maxLength != Integer.MAX_VALUE && trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
