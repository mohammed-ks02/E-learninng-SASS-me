package com.school.comm.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "conversation",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_conversation_participants",
        columnNames = {"tenant_id", "parent_id", "teacher_id", "student_id"}
    )
)
public class Conversation {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "parent_id", nullable = false, length = 100)
  private String parentId;

  @Column(name = "teacher_id", nullable = false, length = 100)
  private String teacherId;

  @Column(name = "student_id", nullable = false, length = 26)
  private String studentId;

  @Column(length = 500)
  private String subject;

  @Column(name = "last_message_at")
  private Instant lastMessageAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Conversation() {
  }

  private Conversation(
      String id,
      String tenantId,
      String parentId,
      String teacherId,
      String studentId,
      String subject
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.parentId = requireText(parentId, "parentId", 100);
    this.teacherId = requireText(teacherId, "teacherId", 100);
    this.studentId = requireText(studentId, "studentId", 26);
    this.subject = trimToNull(subject, 500);
  }

  public static Conversation create(
      String tenantId,
      String parentId,
      String teacherId,
      String studentId,
      String subject
  ) {
    return new Conversation(IdGenerator.ulid(), tenantId, parentId, teacherId, studentId, subject);
  }

  public void touchLastMessageAt(Instant at) {
    this.lastMessageAt = at == null ? Instant.now() : at;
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

  public String getParentId() {
    return parentId;
  }

  public String getTeacherId() {
    return teacherId;
  }

  public String getStudentId() {
    return studentId;
  }

  public String getSubject() {
    return subject;
  }

  public Instant getLastMessageAt() {
    return lastMessageAt;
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
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
