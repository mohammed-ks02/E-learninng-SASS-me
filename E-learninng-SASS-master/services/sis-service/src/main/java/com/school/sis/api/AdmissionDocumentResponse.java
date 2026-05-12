package com.school.sis.api;

import com.school.sis.domain.AdmissionDocument;
import java.time.Instant;

public record AdmissionDocumentResponse(
    String id,
    String tenantId,
    String admissionId,
    String documentType,
    String mediaId,
    Instant uploadedAt
) {
  public static AdmissionDocumentResponse from(AdmissionDocument document) {
    return new AdmissionDocumentResponse(
        document.getId(),
        document.getTenantId(),
        document.getAdmissionId(),
        document.getDocumentType(),
        document.getMediaId(),
        document.getUploadedAt()
    );
  }
}
