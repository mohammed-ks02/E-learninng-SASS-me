package com.school.people.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTeacherAssignmentRequest(
    @NotBlank(message = "classGroupId is required")
    @Size(max = 26, message = "classGroupId must not exceed 26 characters")
    String classGroupId,
    @NotBlank(message = "subjectId is required")
    @Size(max = 26, message = "subjectId must not exceed 26 characters")
    String subjectId,
    @NotBlank(message = "academicYearId is required")
    @Size(max = 26, message = "academicYearId must not exceed 26 characters")
    String academicYearId
) {
}
