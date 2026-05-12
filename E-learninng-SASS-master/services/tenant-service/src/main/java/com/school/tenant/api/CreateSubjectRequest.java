package com.school.tenant.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateSubjectRequest(
    @NotBlank(message = "name is required")
    @Size(max = 200, message = "name must not exceed 200 characters")
    String name,
    @Size(max = 20, message = "code must not exceed 20 characters")
    String code,
    @NotNull(message = "coefficient is required")
    @DecimalMin(value = "0.00", inclusive = false, message = "coefficient must be greater than 0.00")
    BigDecimal coefficient
) {
}
