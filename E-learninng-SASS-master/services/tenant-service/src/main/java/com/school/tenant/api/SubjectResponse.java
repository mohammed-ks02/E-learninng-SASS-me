package com.school.tenant.api;

import com.school.tenant.domain.Subject;
import java.math.BigDecimal;
import java.time.Instant;

public record SubjectResponse(
    String id,
    String tenantId,
    String academicYearId,
    String name,
    String code,
    BigDecimal coefficient,
    Instant createdAt
) {
  public static SubjectResponse from(Subject subject) {
    return new SubjectResponse(
        subject.getId(),
        subject.getTenantId(),
        subject.getAcademicYearId(),
        subject.getName(),
        subject.getCode(),
        subject.getCoefficient(),
        subject.getCreatedAt()
    );
  }
}
