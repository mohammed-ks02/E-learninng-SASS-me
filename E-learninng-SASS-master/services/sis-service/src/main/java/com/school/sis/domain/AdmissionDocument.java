package com.school.sis.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "admission_document")
public class AdmissionDocument {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "admission_id", nullable = false, length = 26)
  private String admissionId;

  @Column(name = "document_type", nullable = false, length = 50)
  private String documentType;

  @Column(name = "media_id", nullable = false, length = 26)
  private String mediaId;

  @Column(name = "uploaded_at", nullable = false, updatable = false)
  private Instant uploadedAt;

  protected AdmissionDocument() {
  }

  private AdmissionDocument(
      String id,
      String tenantId,
      String admissionId,
      String documentType,
      String mediaId
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.admissionId = requireText(admissionId, "admissionId", 26);
    this.documentType = requireText(documentType, "documentType", 50);
    this.mediaId = requireText(mediaId, "mediaId", 26);
  }

  public static AdmissionDocument create(
      String tenantId,
      String admissionId,
      String documentType,
      String mediaId
  ) {
    return new AdmissionDocument(IdGenerator.ulid(), tenantId, admissionId, documentType, mediaId);
  }

  @PrePersist
  void onCreate() {
    if (uploadedAt == null) {
      uploadedAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getAdmissionId() {
    return admissionId;
  }

  public String getDocumentType() {
    return documentType;
  }

  public String getMediaId() {
    return mediaId;
  }

  public Instant getUploadedAt() {
    return uploadedAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    String trimmed = value.trim();
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
