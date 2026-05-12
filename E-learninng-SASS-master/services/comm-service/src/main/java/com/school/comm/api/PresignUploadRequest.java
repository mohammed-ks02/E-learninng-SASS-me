package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PresignUploadRequest(
    @NotBlank(message = "filename is required")
    @Size(max = 500, message = "filename must not exceed 500 characters")
    String filename,
    @Size(max = 100, message = "contentType must not exceed 100 characters")
    String contentType,
    @NotNull(message = "sizeBytes is required")
    @Positive(message = "sizeBytes must be greater than 0")
    Long sizeBytes
) {
}
