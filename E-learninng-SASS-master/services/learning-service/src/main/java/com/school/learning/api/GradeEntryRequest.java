package com.school.learning.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record GradeEntryRequest(
    @NotBlank(message = "studentId is required")
    String studentId,
    @NotNull(message = "score is required")
    @DecimalMin(value = "0.00", message = "score must be greater than or equal to zero")
    BigDecimal score,
    @Size(max = 1000, message = "comment must not exceed 1000 characters")
    String comment
) {
}
