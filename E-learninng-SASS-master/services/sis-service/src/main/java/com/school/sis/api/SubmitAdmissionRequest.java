package com.school.sis.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SubmitAdmissionRequest(
    @NotBlank(message = "parentId is required")
    @Size(max = 26, message = "parentId must not exceed 26 characters")
    String parentId,
    @NotBlank(message = "academicYearId is required")
    @Size(max = 26, message = "academicYearId must not exceed 26 characters")
    String academicYearId,
    @NotBlank(message = "levelId is required")
    @Size(max = 26, message = "levelId must not exceed 26 characters")
    String levelId,
    @NotBlank(message = "studentFirstName is required")
    @Size(max = 100, message = "studentFirstName must not exceed 100 characters")
    String studentFirstName,
    @NotBlank(message = "studentLastName is required")
    @Size(max = 100, message = "studentLastName must not exceed 100 characters")
    String studentLastName,
    @NotNull(message = "studentBirthDate is required")
    LocalDate studentBirthDate
) {
}
