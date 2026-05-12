package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
    @NotBlank(message = "teacherId is required")
    @Size(max = 100, message = "teacherId must not exceed 100 characters")
    String teacherId,
    @NotBlank(message = "parentId is required")
    @Size(max = 100, message = "parentId must not exceed 100 characters")
    String parentId,
    @NotBlank(message = "studentId is required")
    @Size(max = 26, message = "studentId must not exceed 26 characters")
    String studentId,
    @Size(max = 500, message = "subject must not exceed 500 characters")
    String subject
) {
}
