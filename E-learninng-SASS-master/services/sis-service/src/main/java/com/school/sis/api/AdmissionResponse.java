package com.school.sis.api;

import com.school.sis.domain.AdmissionApplication;
import java.time.Instant;
import java.time.LocalDate;

public record AdmissionResponse(
    String id,
    String tenantId,
    String academicYearId,
    String levelId,
    String studentFirstName,
    String studentLastName,
    LocalDate studentBirthDate,
    String parentId,
    String status,
    String rejectionReason,
    Instant submittedAt,
    Instant reviewedAt,
    String reviewedBy,
    Instant createdAt,
    Instant updatedAt
) {
  public static AdmissionResponse from(AdmissionApplication admission) {
    return new AdmissionResponse(
        admission.getId(),
        admission.getTenantId(),
        admission.getAcademicYearId(),
        admission.getLevelId(),
        admission.getStudentFirstName(),
        admission.getStudentLastName(),
        admission.getStudentBirthDate(),
        admission.getParentId(),
        admission.getStatus(),
        admission.getRejectionReason(),
        admission.getSubmittedAt(),
        admission.getReviewedAt(),
        admission.getReviewedBy(),
        admission.getCreatedAt(),
        admission.getUpdatedAt()
    );
  }
}
