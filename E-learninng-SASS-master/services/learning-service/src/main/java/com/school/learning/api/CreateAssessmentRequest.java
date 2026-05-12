package com.school.learning.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateAssessmentRequest(
    @NotBlank(message = "classGroupId is required")
    String classGroupId,
    @NotBlank(message = "academicYearId is required")
    String academicYearId,
    @NotBlank(message = "subjectId is required")
    String subjectId,
    @NotBlank(message = "title is required")
    @Size(max = 200, message = "title must not exceed 200 characters")
    String title,
    @NotNull(message = "assessmentDate is required")
    LocalDate assessmentDate,
    @NotNull(message = "maxScore is required")
    @DecimalMin(value = "0.01", message = "maxScore must be greater than zero")
    BigDecimal maxScore,
    @NotNull(message = "coefficient is required")
    @DecimalMin(value = "0.01", message = "coefficient must be greater than zero")
    BigDecimal coefficient
) {
}
