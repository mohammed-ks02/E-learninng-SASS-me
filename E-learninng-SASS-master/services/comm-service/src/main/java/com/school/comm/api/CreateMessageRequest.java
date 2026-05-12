package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMessageRequest(
    @NotBlank(message = "body is required")
    String body,
    @Size(max = 26, message = "mediaId must not exceed 26 characters")
    String mediaId
) {
}
