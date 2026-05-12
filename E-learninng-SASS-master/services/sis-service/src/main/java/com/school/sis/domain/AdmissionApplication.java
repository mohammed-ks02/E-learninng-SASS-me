package com.school.sis.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "admission_application")
public class AdmissionApplication {
  public static final String STATUS_SUBMITTED = "SUBMITTED";
  public static final String STATUS_UNDER_REVIEW = "UNDER_REVIEW";
  public static final String STATUS_APPROVED = "APPROVED";
  public static final String STATUS_REJECTED = "REJECTED";
  public static final String STATUS_WITHDRAWN = "WITHDRAWN";

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "academic_year_id", nullable = false, length = 26)
  private String academicYearId;

  @Column(name = "level_id", nullable = false, length = 26)
  private String levelId;

  @Column(name = "student_first_name", nullable = false, length = 100)
  private String studentFirstName;

  @Column(name = "student_last_name", nullable = false, length = 100)
  private String studentLastName;

  @Column(name = "student_birth_date")
  private LocalDate studentBirthDate;

  @Column(name = "parent_id", nullable = false, length = 26)
  private String parentId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "rejection_reason")
  private String rejectionReason;

  @Column(name = "submitted_at", nullable = false, updatable = false)
  private Instant submittedAt;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "reviewed_by", length = 26)
  private String reviewedBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected AdmissionApplication() {
  }

  private AdmissionApplication(
      String id,
      String tenantId,
      String academicYearId,
      String levelId,
      String studentFirstName,
      String studentLastName,
      LocalDate studentBirthDate,
      String parentId
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.levelId = requireText(levelId, "levelId", 26);
    this.studentFirstName = requireText(studentFirstName, "studentFirstName", 100);
    this.studentLastName = requireText(studentLastName, "studentLastName", 100);
    this.studentBirthDate = studentBirthDate;
    this.parentId = requireText(parentId, "parentId", 26);
    this.status = STATUS_SUBMITTED;
  }

  public static AdmissionApplication submit(
      String tenantId,
      String academicYearId,
      String levelId,
      String studentFirstName,
      String studentLastName,
      LocalDate studentBirthDate,
      String parentId
  ) {
    return new AdmissionApplication(
        IdGenerator.ulid(),
        tenantId,
        academicYearId,
        levelId,
        studentFirstName,
        studentLastName,
        studentBirthDate,
        parentId
    );
  }

  public void markUnderReview(String reviewerId) {
    this.status = STATUS_UNDER_REVIEW;
    this.reviewedBy = requireText(reviewerId, "reviewerId", 26);
    this.reviewedAt = Instant.now();
    this.rejectionReason = null;
    this.updatedAt = Instant.now();
  }

  public void approve(String reviewerId) {
    this.status = STATUS_APPROVED;
    this.reviewedBy = requireText(reviewerId, "reviewerId", 26);
    this.reviewedAt = Instant.now();
    this.rejectionReason = null;
    this.updatedAt = Instant.now();
  }

  public void reject(String reason, String reviewerId) {
    this.status = STATUS_REJECTED;
    this.rejectionReason = requireText(reason, "reason", 1000);
    this.reviewedBy = requireText(reviewerId, "reviewerId", 26);
    this.reviewedAt = Instant.now();
    this.updatedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (submittedAt == null) {
      submittedAt = now;
    }
    if (createdAt == null) {
      createdAt = now;
    }
    if (updatedAt == null) {
      updatedAt = now;
    }
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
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

  public String getLevelId() {
    return levelId;
  }

  public String getStudentFirstName() {
    return studentFirstName;
  }

  public String getStudentLastName() {
    return studentLastName;
  }

  public LocalDate getStudentBirthDate() {
    return studentBirthDate;
  }

  public String getParentId() {
    return parentId;
  }

  public String getStatus() {
    return status;
  }

  public String getRejectionReason() {
    return rejectionReason;
  }

  public Instant getSubmittedAt() {
    return submittedAt;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }

  public String getReviewedBy() {
    return reviewedBy;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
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
