package com.school.learning.api;

import com.school.learning.domain.ReportCard;
import java.math.BigDecimal;
import java.time.Instant;

public record ReportCardResponse(
    String id,
    String tenantId,
    String studentId,
    String academicYearId,
    String termId,
    BigDecimal overallAverage,
    String pdfMediaId,
    Instant generatedAt,
    boolean published,
    Instant createdAt
) {
  public static ReportCardResponse from(ReportCard reportCard) {
    return new ReportCardResponse(
        reportCard.getId(),
        reportCard.getTenantId(),
        reportCard.getStudentId(),
        reportCard.getAcademicYearId(),
        reportCard.getTermId(),
        reportCard.getOverallAverage(),
        reportCard.getPdfMediaId(),
        reportCard.getGeneratedAt(),
        reportCard.isPublished(),
        reportCard.getCreatedAt()
    );
  }
}
