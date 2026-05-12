package com.school.people.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "teacher_assignment")
public class TeacherAssignment {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "teacher_id", nullable = false, length = 26)
  private String teacherId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
  private Profile teacher;

  @Column(name = "class_group_id", nullable = false, length = 26)
  private String classGroupId;

  @Column(name = "subject_id", nullable = false, length = 26)
  private String subjectId;

  @Column(name = "academic_year_id", nullable = false, length = 26)
  private String academicYearId;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected TeacherAssignment() {
  }

  private TeacherAssignment(
      String id,
      String tenantId,
      String teacherId,
      String classGroupId,
      String subjectId,
      String academicYearId
  ) {
    this.id = requireText(id, "id");
    this.tenantId = requireText(tenantId, "tenantId");
    this.teacherId = requireText(teacherId, "teacherId");
    this.classGroupId = requireText(classGroupId, "classGroupId");
    this.subjectId = requireText(subjectId, "subjectId");
    this.academicYearId = requireText(academicYearId, "academicYearId");
  }

  public static TeacherAssignment create(
      String tenantId,
      String teacherId,
      String classGroupId,
      String subjectId,
      String academicYearId
  ) {
    return new TeacherAssignment(
        IdGenerator.ulid(),
        tenantId,
        teacherId,
        classGroupId,
        subjectId,
        academicYearId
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

  public String getTeacherId() {
    return teacherId;
  }

  public String getClassGroupId() {
    return classGroupId;
  }

  public String getSubjectId() {
    return subjectId;
  }

  public String getAcademicYearId() {
    return academicYearId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " is required");
    }
    return value.trim();
  }
}
