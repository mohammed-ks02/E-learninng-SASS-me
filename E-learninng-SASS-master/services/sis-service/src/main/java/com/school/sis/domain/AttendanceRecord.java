package com.school.sis.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "attendance_record")
public class AttendanceRecord {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "session_id", nullable = false, length = 26)
  private String sessionId;

  @Column(name = "student_id", nullable = false, length = 26)
  private String studentId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(length = 200)
  private String reason;

  @Column(name = "media_id", length = 26)
  private String mediaId;

  @Column(name = "marked_by", nullable = false, length = 26)
  private String markedBy;

  @Column(name = "marked_at", nullable = false)
  private Instant markedAt;

  protected AttendanceRecord() {
  }

  private AttendanceRecord(
      String id,
      String tenantId,
      String sessionId,
      String studentId,
      String status,
      String reason,
      String mediaId,
      String markedBy
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.sessionId = requireText(sessionId, "sessionId", 26);
    this.studentId = requireText(studentId, "studentId", 26);
    this.status = requireText(status, "status", 20);
    this.reason = trimToNull(reason, 200);
    this.mediaId = trimToNull(mediaId, 26);
    this.markedBy = requireText(markedBy, "markedBy", 26);
  }

  public static AttendanceRecord create(
      String tenantId,
      String sessionId,
      String studentId,
      String status,
      String reason,
      String mediaId,
      String markedBy
  ) {
    return new AttendanceRecord(
        IdGenerator.ulid(),
        tenantId,
        sessionId,
        studentId,
        status,
        reason,
        mediaId,
        markedBy
    );
  }

  public void updateMark(String status, String reason, String mediaId, String markedBy) {
    this.status = requireText(status, "status", 20);
    this.reason = trimToNull(reason, 200);
    this.mediaId = trimToNull(mediaId, 26);
    this.markedBy = requireText(markedBy, "markedBy", 26);
    this.markedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    if (markedAt == null) {
      markedAt = Instant.now();
    }
  }

  @PreUpdate
  void onUpdate() {
    markedAt = Instant.now();
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getSessionId() {
    return sessionId;
  }

  public String getStudentId() {
    return studentId;
  }

  public String getStatus() {
    return status;
  }

  public String getReason() {
    return reason;
  }

  public String getMediaId() {
    return mediaId;
  }

  public String getMarkedBy() {
    return markedBy;
  }

  public Instant getMarkedAt() {
    return markedAt;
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
