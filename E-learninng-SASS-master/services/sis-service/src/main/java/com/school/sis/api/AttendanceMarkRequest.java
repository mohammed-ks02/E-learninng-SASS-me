package com.school.sis.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AttendanceMarkRequest(
    @NotBlank(message = "studentId is required")
    @Size(max = 26, message = "studentId must not exceed 26 characters")
    String studentId,
    @NotBlank(message = "status is required")
    @Size(max = 20, message = "status must not exceed 20 characters")
    String status,
    @Size(max = 200, message = "reason must not exceed 200 characters")
    String reason,
    @Size(max = 26, message = "mediaId must not exceed 26 characters")
    String mediaId
) {
}
