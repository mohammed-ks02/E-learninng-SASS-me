package com.school.learning.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Set;

@Entity
@Table(name = "timetable_slot")
public class TimetableSlot {
  private static final Set<String> ALLOWED_DAYS = Set.of(
      "MONDAY",
      "TUESDAY",
      "WEDNESDAY",
      "THURSDAY",
      "FRIDAY",
      "SATURDAY"
  );

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "academic_year_id", nullable = false, length = 26)
  private String academicYearId;

  @Column(name = "class_group_id", nullable = false, length = 26)
  private String classGroupId;

  @Column(name = "subject_id", nullable = false, length = 26)
  private String subjectId;

  @Column(name = "teacher_id", nullable = false, length = 26)
  private String teacherId;

  @Column(name = "day_of_week", nullable = false, length = 10)
  private String dayOfWeek;

  @Column(name = "start_time", nullable = false)
  private LocalTime startTime;

  @Column(name = "end_time", nullable = false)
  private LocalTime endTime;

  @Column(length = 50)
  private String room;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected TimetableSlot() {
  }

  private TimetableSlot(
      String id,
      String tenantId,
      String academicYearId,
      String classGroupId,
      String subjectId,
      String teacherId,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String room
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.classGroupId = requireText(classGroupId, "classGroupId", 26);
    this.subjectId = requireText(subjectId, "subjectId", 26);
    this.teacherId = requireText(teacherId, "teacherId", 26);
    this.dayOfWeek = normalizeDayOfWeek(dayOfWeek);
    this.startTime = requireTime(startTime, "startTime");
    this.endTime = requireTime(endTime, "endTime");
    if (!this.startTime.isBefore(this.endTime)) {
      throw new IllegalArgumentException("startTime must be before endTime");
    }
    this.room = trimToNull(room, 50);
  }

  public static TimetableSlot create(
      String tenantId,
      String academicYearId,
      String classGroupId,
      String subjectId,
      String teacherId,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String room
  ) {
    return new TimetableSlot(
        IdGenerator.ulid(),
        tenantId,
        academicYearId,
        classGroupId,
        subjectId,
        teacherId,
        dayOfWeek,
        startTime,
        endTime,
        room
    );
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

  public String getAcademicYearId() {
    return academicYearId;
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

  public String getDayOfWeek() {
    return dayOfWeek;
  }

  public LocalTime getStartTime() {
    return startTime;
  }

  public LocalTime getEndTime() {
    return endTime;
  }

  public String getRoom() {
    return room;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public static String normalizeDayOfWeek(String value) {
    String normalized = requireText(value, "dayOfWeek", 10).toUpperCase(Locale.ROOT);
    if (!ALLOWED_DAYS.contains(normalized)) {
      throw new IllegalArgumentException("dayOfWeek must be between MONDAY and SATURDAY");
    }
    return normalized;
  }

  private static String requireText(String value, String field, int maxLength) {
    String normalized = trimToNull(value, maxLength);
    if (normalized == null) {
      throw new IllegalArgumentException(field + " is required");
    }
    return normalized;
  }

  private static LocalTime requireTime(LocalTime value, String field) {
    if (value == null) {
      throw new IllegalArgumentException(field + " is required");
    }
    return value;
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
