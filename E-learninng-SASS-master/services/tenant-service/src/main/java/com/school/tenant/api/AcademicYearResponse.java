package com.school.tenant.api;

import com.school.tenant.domain.AcademicYear;
import java.time.Instant;
import java.time.LocalDate;

public record AcademicYearResponse(
    String id,
    String tenantId,
    String name,
    LocalDate startDate,
    LocalDate endDate,
    boolean active,
    Instant createdAt
) {
  public static AcademicYearResponse from(AcademicYear academicYear) {
    return new AcademicYearResponse(
        academicYear.getId(),
        academicYear.getTenantId(),
        academicYear.getName(),
        academicYear.getStartDate(),
        academicYear.getEndDate(),
        academicYear.isActive(),
        academicYear.getCreatedAt()
    );
  }
}
