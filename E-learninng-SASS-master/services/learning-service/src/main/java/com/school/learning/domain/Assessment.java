package com.school.learning.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "assessment")
public class Assessment {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "academic_year_id", length = 26)
  private String academicYearId;

  @Column(name = "class_group_id", nullable = false, length = 26)
  private String classGroupId;

  @Column(name = "subject_id", nullable = false, length = 26)
  private String subjectId;

  @Column(name = "teacher_id", nullable = false, length = 26)
  private String teacherId;

  @Column(nullable = false, length = 200)
  private String title;

  @Column(name = "assessment_date", nullable = false)
  private LocalDate assessmentDate;

  @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
  private BigDecimal maxScore;

  @Column(nullable = false, precision = 4, scale = 2)
  private BigDecimal coefficient;

  @Column(nullable = false)
  private boolean published;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Assessment() {
  }

  private Assessment(
      String id,
      String tenantId,
      String academicYearId,
      String classGroupId,
      String subjectId,
      String teacherId,
      String title,
      LocalDate assessmentDate,
      BigDecimal maxScore,
      BigDecimal coefficient
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.classGroupId = requireText(classGroupId, "classGroupId", 26);
    this.subjectId = requireText(subjectId, "subjectId", 26);
    this.teacherId = requireText(teacherId, "teacherId", 26);
    this.title = requireText(title, "title", 200);
    this.assessmentDate = requireDate(assessmentDate);
    this.maxScore = requirePositiveDecimal(maxScore, "maxScore", 6, 2);
    this.coefficient = requirePositiveDecimal(coefficient, "coefficient", 4, 2);
    this.published = false;
  }

  public static Assessment create(
      String tenantId,
      String academicYearId,
      String classGroupId,
      String subjectId,
      String teacherId,
      String title,
      LocalDate assessmentDate,
      BigDecimal maxScore,
      BigDecimal coefficient
  ) {
    return new Assessment(
        IdGenerator.ulid(),
        tenantId,
        academicYearId,
        classGroupId,
        subjectId,
        teacherId,
        title,
        assessmentDate,
        maxScore,
        coefficient
    );
  }

  public boolean publish() {
    if (published) {
      return false;
    }
    published = true;
    publishedAt = Instant.now();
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

  public String getTitle() {
    return title;
  }

  public LocalDate getAssessmentDate() {
    return assessmentDate;
  }

  public BigDecimal getMaxScore() {
    return maxScore;
  }

  public BigDecimal getCoefficient() {
    return coefficient;
  }

  public boolean isPublished() {
    return published;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String field, int maxLength) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " is required");
    }
    String trimmed = value.trim();
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException(field + " exceeds " + maxLength + " characters");
    }
    return trimmed;
  }

  private static LocalDate requireDate(LocalDate value) {
    if (value == null) {
      throw new IllegalArgumentException("assessmentDate is required");
    }
    return value;
  }

  private static BigDecimal requirePositiveDecimal(
      BigDecimal value,
      String field,
      int precision,
      int scale
  ) {
    if (value == null || value.signum() <= 0) {
      throw new IllegalArgumentException(field + " must be greater than zero");
    }
    BigDecimal normalized = value.setScale(scale, RoundingMode.HALF_UP);
    if (normalized.precision() > precision) {
      throw new IllegalArgumentException(field + " exceeds precision");
    }
    return normalized;
  }
}
