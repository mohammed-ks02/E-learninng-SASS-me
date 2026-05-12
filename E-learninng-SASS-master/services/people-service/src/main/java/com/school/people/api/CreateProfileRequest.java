package com.school.people.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProfileRequest(
    @NotBlank(message = "keycloakUserId is required")
    @Size(max = 100, message = "keycloakUserId must not exceed 100 characters")
    String keycloakUserId,
    @NotBlank(message = "role is required")
    @Size(max = 20, message = "role must not exceed 20 characters")
    String role,
    @NotBlank(message = "firstName is required")
    @Size(max = 100, message = "firstName must not exceed 100 characters")
    String firstName,
    @NotBlank(message = "lastName is required")
    @Size(max = 100, message = "lastName must not exceed 100 characters")
    String lastName,
    @NotBlank(message = "email is required")
    @Email(message = "email must be a well-formed email address")
    @Size(max = 200, message = "email must not exceed 200 characters")
    String email,
    @Size(max = 30, message = "phone must not exceed 30 characters")
    String phone,
    @Size(max = 26, message = "avatarMediaId must not exceed 26 characters")
    String avatarMediaId,
    @Size(max = 20, message = "status must not exceed 20 characters")
    String status
) {
}
