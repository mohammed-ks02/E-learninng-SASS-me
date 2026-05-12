package com.school.learning.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Entity
@Table(name = "grade")
public class Grade {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "assessment_id", nullable = false, length = 26)
  private String assessmentId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "assessment_id", insertable = false, updatable = false)
  private Assessment assessment;

  @Column(name = "student_id", nullable = false, length = 26)
  private String studentId;

  @Column(precision = 6, scale = 2)
  private BigDecimal score;

  @Column(columnDefinition = "TEXT")
  private String comment;

  @Column(name = "entered_by", nullable = false, length = 26)
  private String enteredBy;

  @Column(name = "entered_at", nullable = false)
  private Instant enteredAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected Grade() {
  }

  private Grade(
      String id,
      String tenantId,
      String assessmentId,
      String studentId,
      BigDecimal score,
      String comment,
      String enteredBy
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.assessmentId = requireText(assessmentId, "assessmentId", 26);
    this.studentId = requireText(studentId, "studentId", 26);
    this.score = requireScore(score);
    this.comment = trimToNull(comment);
    this.enteredBy = requireText(enteredBy, "enteredBy", 26);
  }

  public static Grade create(
      String tenantId,
      String assessmentId,
      String studentId,
      BigDecimal score,
      String comment,
      String enteredBy
  ) {
    return new Grade(IdGenerator.ulid(), tenantId, assessmentId, studentId, score, comment, enteredBy);
  }

  public void update(String enteredBy, BigDecimal score, String comment) {
    this.enteredBy = requireText(enteredBy, "enteredBy", 26);
    this.score = requireScore(score);
    this.comment = trimToNull(comment);
    this.updatedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (enteredAt == null) {
      enteredAt = now;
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

  public String getAssessmentId() {
    return assessmentId;
  }

  public Assessment getAssessment() {
    return assessment;
  }

  public String getStudentId() {
    return studentId;
  }

  public BigDecimal getScore() {
    return score;
  }

  public String getComment() {
    return comment;
  }

  public String getEnteredBy() {
    return enteredBy;
  }

  public Instant getEnteredAt() {
    return enteredAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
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

  private static BigDecimal requireScore(BigDecimal value) {
    if (value == null) {
      throw new IllegalArgumentException("score is required");
    }
    return value.setScale(2, RoundingMode.HALF_UP);
  }

  private static String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
