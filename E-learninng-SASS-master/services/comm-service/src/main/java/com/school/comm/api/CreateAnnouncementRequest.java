package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAnnouncementRequest(
    @NotBlank(message = "scope is required")
    @Size(max = 20, message = "scope must not exceed 20 characters")
    String scope,
    @Size(max = 26, message = "targetClassId must not exceed 26 characters")
    String targetClassId,
    @NotBlank(message = "title is required")
    @Size(max = 500, message = "title must not exceed 500 characters")
    String title,
    @NotBlank(message = "body is required")
    String body
) {
}
