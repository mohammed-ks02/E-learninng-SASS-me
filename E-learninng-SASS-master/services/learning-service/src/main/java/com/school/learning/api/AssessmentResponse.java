package com.school.learning.api;

import com.school.learning.domain.Assessment;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record AssessmentResponse(
    String id,
    String tenantId,
    String academicYearId,
    String classGroupId,
    String subjectId,
    String teacherId,
    String title,
    LocalDate assessmentDate,
    BigDecimal maxScore,
    BigDecimal coefficient,
    boolean published,
    Instant publishedAt,
    Instant createdAt
) {
  public static AssessmentResponse from(Assessment assessment) {
    return new AssessmentResponse(
        assessment.getId(),
        assessment.getTenantId(),
        assessment.getAcademicYearId(),
        assessment.getClassGroupId(),
        assessment.getSubjectId(),
        assessment.getTeacherId(),
        assessment.getTitle(),
        assessment.getAssessmentDate(),
        assessment.getMaxScore(),
        assessment.getCoefficient(),
        assessment.isPublished(),
        assessment.getPublishedAt(),
        assessment.getCreatedAt()
    );
  }
}
