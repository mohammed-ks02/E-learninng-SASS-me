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

@Entity
@Table(name = "report_card")
public class ReportCard {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "student_id", nullable = false, length = 26)
  private String studentId;

  @Column(name = "academic_year_id", nullable = false, length = 26)
  private String academicYearId;

  @Column(name = "term_id", length = 26)
  private String termId;

  @Column(name = "overall_average", precision = 5, scale = 2)
  private BigDecimal overallAverage;

  @Column(name = "pdf_media_id", length = 26)
  private String pdfMediaId;

  @Column(name = "generated_at")
  private Instant generatedAt;

  @Column(nullable = false)
  private boolean published;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected ReportCard() {
  }

  private ReportCard(
      String id,
      String tenantId,
      String studentId,
      String academicYearId,
      String termId,
      BigDecimal overallAverage
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.studentId = requireText(studentId, "studentId", 26);
    this.academicYearId = requireText(academicYearId, "academicYearId", 26);
    this.termId = trimToNull(termId, 26);
    this.overallAverage = normalizeAverage(overallAverage);
    this.published = false;
  }

  public static ReportCard create(
      String tenantId,
      String studentId,
      String academicYearId,
      String termId,
      BigDecimal overallAverage
  ) {
    return new ReportCard(IdGenerator.ulid(), tenantId, studentId, academicYearId, termId, overallAverage);
  }

  public void attachPdf(String pdfMediaId) {
    this.pdfMediaId = requireText(pdfMediaId, "pdfMediaId", 26);
    this.generatedAt = Instant.now();
  }

  public boolean publish() {
    if (published) {
      return false;
    }
    published = true;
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

  public String getStudentId() {
    return studentId;
  }

  public String getAcademicYearId() {
    return academicYearId;
  }

  public String getTermId() {
    return termId;
  }

  public BigDecimal getOverallAverage() {
    return overallAverage;
  }

  public String getPdfMediaId() {
    return pdfMediaId;
  }

  public Instant getGeneratedAt() {
    return generatedAt;
  }

  public boolean isPublished() {
    return published;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String field, int maxLength) {
    String normalized = trimToNull(value, maxLength);
    if (normalized == null) {
      throw new IllegalArgumentException(field + " is required");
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

  private static BigDecimal normalizeAverage(BigDecimal value) {
    if (value == null) {
      return null;
    }
    return value.setScale(2, RoundingMode.HALF_UP);
  }
}
