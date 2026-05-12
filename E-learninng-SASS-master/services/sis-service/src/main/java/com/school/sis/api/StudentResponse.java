package com.school.sis.api;

import com.school.sis.domain.Student;
import java.time.Instant;
import java.time.LocalDate;

public record StudentResponse(
    String id,
    String tenantId,
    String keycloakUserId,
    String admissionId,
    String firstName,
    String lastName,
    LocalDate birthDate,
    String classGroupId,
    String levelId,
    String status,
    Instant enrolledAt,
    Instant createdAt,
    Instant updatedAt
) {
  public static StudentResponse from(Student student) {
    return new StudentResponse(
        student.getId(),
        student.getTenantId(),
        student.getKeycloakUserId(),
        student.getAdmissionId(),
        student.getFirstName(),
        student.getLastName(),
        student.getBirthDate(),
        student.getClassGroupId(),
        student.getLevelId(),
        student.getStatus(),
        student.getEnrolledAt(),
        student.getCreatedAt(),
        student.getUpdatedAt()
    );
  }
}
