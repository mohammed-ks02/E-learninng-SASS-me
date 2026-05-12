package com.school.tenant.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTenantRequest(
    @NotBlank(message = "name is required")
    @Size(max = 200, message = "name must not exceed 200 characters")
    String name,
    @NotBlank(message = "slug is required")
    @Size(max = 100, message = "slug must not exceed 100 characters")
    @Pattern(
        regexp = "^[a-z0-9-]+$",
        message = "slug must use lowercase letters, numbers and hyphens"
    )
    String slug,
    @Size(max = 50, message = "plan must not exceed 50 characters")
    String plan,
    @Email(message = "contactEmail must be a well-formed email address")
    @Size(max = 200, message = "contactEmail must not exceed 200 characters")
    String contactEmail
) {
}
