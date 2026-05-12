package com.school.tenant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateClassGroupRequest(
    @NotBlank(message = "name is required")
    @Size(max = 100, message = "name must not exceed 100 characters")
    String name,
    @Positive(message = "capacity must be greater than 0")
    Integer capacity,
    @Size(max = 50, message = "room must not exceed 50 characters")
    String room
) {
}
