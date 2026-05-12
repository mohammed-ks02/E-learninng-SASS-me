package com.school.comm.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "media_object")
public class MediaObject {
  public static final String STATUS_PENDING = "PENDING";
  public static final String STATUS_UPLOADED = "UPLOADED";
  public static final String STATUS_DELETED = "DELETED";

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "uploaded_by", nullable = false, length = 100)
  private String uploadedBy;

  @Column(nullable = false, length = 100)
  private String bucket;

  @Column(name = "object_key", nullable = false, length = 500)
  private String objectKey;

  @Column(name = "original_filename", length = 500)
  private String originalFilename;

  @Column(name = "content_type", length = 100)
  private String contentType;

  @Column(name = "size_bytes")
  private Long sizeBytes;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "uploaded_at")
  private Instant uploadedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected MediaObject() {
  }

  private MediaObject(
      String id,
      String tenantId,
      String uploadedBy,
      String bucket,
      String objectKey,
      String originalFilename,
      String contentType,
      Long sizeBytes
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.uploadedBy = requireText(uploadedBy, "uploadedBy", 100);
    this.bucket = requireText(bucket, "bucket", 100);
    this.objectKey = requireText(objectKey, "objectKey", 500);
    this.originalFilename = trimToNull(originalFilename, 500);
    this.contentType = trimToNull(contentType, 100);
    this.sizeBytes = sizeBytes;
    this.status = STATUS_PENDING;
  }

  public static MediaObject createPending(
      String tenantId,
      String uploadedBy,
      String bucket,
      String objectKey,
      String originalFilename,
      String contentType,
      Long sizeBytes
  ) {
    return new MediaObject(
        IdGenerator.ulid(),
        tenantId,
        uploadedBy,
        bucket,
        objectKey,
        originalFilename,
        contentType,
        sizeBytes
    );
  }

  public void markUploaded() {
    this.status = STATUS_UPLOADED;
    this.uploadedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  @PreUpdate
  void onUpdate() {
    if (STATUS_UPLOADED.equals(status) && uploadedAt == null) {
      uploadedAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getUploadedBy() {
    return uploadedBy;
  }

  public String getBucket() {
    return bucket;
  }

  public String getObjectKey() {
    return objectKey;
  }

  public String getOriginalFilename() {
    return originalFilename;
  }

  public String getContentType() {
    return contentType;
  }

  public Long getSizeBytes() {
    return sizeBytes;
  }

  public String getStatus() {
    return status;
  }

  public Instant getUploadedAt() {
    return uploadedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    String normalized = trimToNull(value, maxLength);
    if (normalized == null) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    return normalized;
  }

  private static String trimToNull(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
