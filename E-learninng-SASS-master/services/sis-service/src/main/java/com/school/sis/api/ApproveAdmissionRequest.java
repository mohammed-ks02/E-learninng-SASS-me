package com.school.sis.api;

import jakarta.validation.constraints.Size;

public record ApproveAdmissionRequest(
    @Size(max = 100, message = "keycloakUserId must not exceed 100 characters")
    String keycloakUserId,
    @Size(max = 26, message = "classGroupId must not exceed 26 characters")
    String classGroupId,
    @Size(max = 2000, message = "medicalNotes must not exceed 2000 characters")
    String medicalNotes
) {
}
