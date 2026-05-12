package com.school.comm.api;

import com.school.comm.domain.MediaObject;
import java.time.Instant;

public record MediaObjectResponse(
    String id,
    String tenantId,
    String uploadedBy,
    String bucket,
    String objectKey,
    String originalFilename,
    String contentType,
    Long sizeBytes,
    String status,
    Instant uploadedAt,
    Instant createdAt
) {
  public static MediaObjectResponse from(MediaObject mediaObject) {
    return new MediaObjectResponse(
        mediaObject.getId(),
        mediaObject.getTenantId(),
        mediaObject.getUploadedBy(),
        mediaObject.getBucket(),
        mediaObject.getObjectKey(),
        mediaObject.getOriginalFilename(),
        mediaObject.getContentType(),
        mediaObject.getSizeBytes(),
        mediaObject.getStatus(),
        mediaObject.getUploadedAt(),
        mediaObject.getCreatedAt()
    );
  }
}
