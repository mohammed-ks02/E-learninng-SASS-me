package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InternalUploadBytesRequest(
    @NotBlank(message = "filename is required")
    @Size(max = 500, message = "filename must not exceed 500 characters")
    String filename,
    @Size(max = 100, message = "contentType must not exceed 100 characters")
    String contentType,
    @NotBlank(message = "bytes is required")
    String bytes,
    @NotBlank(message = "tenantId is required")
    @Size(max = 26, message = "tenantId must not exceed 26 characters")
    String tenantId,
    @Size(max = 100, message = "uploadedBy must not exceed 100 characters")
    String uploadedBy
) {
}
