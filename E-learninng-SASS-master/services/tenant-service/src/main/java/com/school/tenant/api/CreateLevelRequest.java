package com.school.tenant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateLevelRequest(
    @NotBlank(message = "name is required")
    @Size(max = 100, message = "name must not exceed 100 characters")
    String name,
    @PositiveOrZero(message = "orderIndex must be greater than or equal to 0")
    int orderIndex
) {
}
