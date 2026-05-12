package com.school.learning.api;

import jakarta.validation.constraints.NotBlank;

public record GenerateReportCardRequest(
    @NotBlank(message = "studentId is required")
    String studentId,
    @NotBlank(message = "academicYearId is required")
    String academicYearId,
    String termId
) {
}
