package com.school.sis.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "attendance_session")
public class AttendanceSession {
  public static final String STATUS_OPEN = "OPEN";
  public static final String STATUS_CLOSED = "CLOSED";

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "class_group_id", nullable = false, length = 26)
  private String classGroupId;

  @Column(name = "subject_id", length = 26)
  private String subjectId;

  @Column(name = "teacher_id", nullable = false, length = 26)
  private String teacherId;

  @Column(name = "session_date", nullable = false)
  private LocalDate sessionDate;

  @Column(name = "start_time")
  private LocalTime startTime;

  @Column(name = "end_time")
  private LocalTime endTime;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected AttendanceSession() {
  }

  private AttendanceSession(
      String id,
      String tenantId,
      String classGroupId,
      String subjectId,
      String teacherId,
      LocalDate sessionDate,
      LocalTime startTime,
      LocalTime endTime
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.classGroupId = requireText(classGroupId, "classGroupId", 26);
    this.subjectId = trimToNull(subjectId, 26);
    this.teacherId = requireText(teacherId, "teacherId", 26);
    this.sessionDate = sessionDate;
    this.startTime = startTime;
    this.endTime = endTime;
    this.status = STATUS_OPEN;
  }

  public static AttendanceSession create(
      String tenantId,
      String classGroupId,
      String subjectId,
      String teacherId,
      LocalDate sessionDate,
      LocalTime startTime,
      LocalTime endTime
  ) {
    return new AttendanceSession(
        IdGenerator.ulid(),
        tenantId,
        classGroupId,
        subjectId,
        teacherId,
        sessionDate,
        startTime,
        endTime
    );
  }

  public void close() {
    this.status = STATUS_CLOSED;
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

  public String getClassGroupId() {
    return classGroupId;
  }

  public String getSubjectId() {
    return subjectId;
  }

  public String getTeacherId() {
    return teacherId;
  }

  public LocalDate getSessionDate() {
    return sessionDate;
  }

  public LocalTime getStartTime() {
    return startTime;
  }

  public LocalTime getEndTime() {
    return endTime;
  }

  public String getStatus() {
    return status;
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
