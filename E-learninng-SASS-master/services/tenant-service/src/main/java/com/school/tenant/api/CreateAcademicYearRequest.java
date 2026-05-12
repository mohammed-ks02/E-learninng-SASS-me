package com.school.tenant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateAcademicYearRequest(
    @NotBlank(message = "name is required")
    @Size(max = 100, message = "name must not exceed 100 characters")
    String name,
    @NotNull(message = "startDate is required")
    LocalDate startDate,
    @NotNull(message = "endDate is required")
    LocalDate endDate,
    boolean active
) {
}
