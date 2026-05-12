package com.school.finance.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateFeePlanRequest(
    @NotBlank(message = "academicYearId is required")
    @Size(max = 26, message = "academicYearId must not exceed 26 characters")
    String academicYearId,
    @NotBlank(message = "name is required")
    @Size(max = 200, message = "name must not exceed 200 characters")
    String name,
    @Size(max = 4000, message = "description must not exceed 4000 characters")
    String description,
    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.00", inclusive = false, message = "amount must be greater than 0.00")
    BigDecimal amount,
    @NotBlank(message = "currency is required")
    @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter uppercase code")
    String currency,
    @Size(max = 50, message = "applicableTo must not exceed 50 characters")
    String applicableTo,
    LocalDate dueDate
) {
}
