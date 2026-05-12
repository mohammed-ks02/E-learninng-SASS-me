package com.school.people.api;

import com.school.people.domain.TeacherAssignment;
import java.time.Instant;

public record TeacherAssignmentResponse(
    String id,
    String tenantId,
    String teacherId,
    String classGroupId,
    String subjectId,
    String academicYearId,
    Instant createdAt
) {
  public static TeacherAssignmentResponse from(TeacherAssignment assignment) {
    return new TeacherAssignmentResponse(
        assignment.getId(),
        assignment.getTenantId(),
        assignment.getTeacherId(),
        assignment.getClassGroupId(),
        assignment.getSubjectId(),
        assignment.getAcademicYearId(),
        assignment.getCreatedAt()
    );
  }
}
