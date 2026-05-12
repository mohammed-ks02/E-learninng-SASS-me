package com.school.sis.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdmissionDocumentRequest(
    @NotBlank(message = "documentType is required")
    @Size(max = 50, message = "documentType must not exceed 50 characters")
    String documentType,
    @NotBlank(message = "mediaId is required")
    @Size(max = 26, message = "mediaId must not exceed 26 characters")
    String mediaId
) {
}
