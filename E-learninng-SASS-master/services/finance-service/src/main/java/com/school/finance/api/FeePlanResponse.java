package com.school.finance.api;

import com.school.finance.domain.FeePlan;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record FeePlanResponse(
    String id,
    String tenantId,
    String academicYearId,
    String name,
    String description,
    BigDecimal amount,
    String currency,
    String applicableTo,
    LocalDate dueDate,
    Instant createdAt
) {
  public static FeePlanResponse from(FeePlan feePlan) {
    return new FeePlanResponse(
        feePlan.getId(),
        feePlan.getTenantId(),
        feePlan.getAcademicYearId(),
        feePlan.getName(),
        feePlan.getDescription(),
        feePlan.getAmount(),
        feePlan.getCurrency(),
        feePlan.getApplicableTo(),
        feePlan.getDueDate(),
        feePlan.getCreatedAt()
    );
  }
}
