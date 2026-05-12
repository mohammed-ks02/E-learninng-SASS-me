package com.school.learning.api;

import com.school.learning.domain.Grade;
import java.math.BigDecimal;
import java.time.Instant;

public record GradeResponse(
    String id,
    String tenantId,
    String assessmentId,
    String studentId,
    BigDecimal score,
    String comment,
    String enteredBy,
    Instant enteredAt,
    Instant updatedAt
) {
  public static GradeResponse from(Grade grade) {
    return new GradeResponse(
        grade.getId(),
        grade.getTenantId(),
        grade.getAssessmentId(),
        grade.getStudentId(),
        grade.getScore(),
        grade.getComment(),
        grade.getEnteredBy(),
        grade.getEnteredAt(),
        grade.getUpdatedAt()
    );
  }
}
