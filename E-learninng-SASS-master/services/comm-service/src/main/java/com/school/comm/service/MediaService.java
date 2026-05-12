package com.school.comm.service;

import com.school.comm.api.MediaObjectResponse;
import com.school.comm.api.PresignUploadRequest;
import com.school.comm.api.PresignedUrlResponse;
import com.school.comm.api.InternalMediaUploadResponse;
import com.school.comm.api.InternalUploadBytesRequest;
import com.school.comm.config.StorageProperties;
import com.school.comm.domain.MediaObject;
import com.school.comm.repository.MediaObjectRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.web.RequestContext;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import software.amazon.awssdk.core.sync.RequestBody;

@Service
public class MediaService {
  private final MediaObjectRepository mediaObjectRepository;
  private final CurrentActorService currentActorService;
  private final StorageProperties storageProperties;
  private final S3Presigner s3Presigner;
  private final S3Client s3Client;
  private final OutboxService outboxService;
  private final RequestAuditContext requestAuditContext;

  public MediaService(
      MediaObjectRepository mediaObjectRepository,
      CurrentActorService currentActorService,
      StorageProperties storageProperties,
      S3Presigner s3Presigner,
      S3Client s3Client,
      OutboxService outboxService,
      RequestAuditContext requestAuditContext
  ) {
    this.mediaObjectRepository = mediaObjectRepository;
    this.currentActorService = currentActorService;
    this.storageProperties = storageProperties;
    this.s3Presigner = s3Presigner;
    this.s3Client = s3Client;
    this.outboxService = outboxService;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public PresignedUrlResponse presignUpload(PresignUploadRequest request) {
    String contentType = validateContentType(request.contentType(), ErrorCode.BAD_REQUEST);
    Long sizeBytes = validateUploadSize(request.sizeBytes(), ErrorCode.BAD_REQUEST);
    String tenantId = currentActorService.tenantId();
    String actorId = currentActorService.subject();
    String objectKey = buildObjectKey(tenantId, request.filename());

    MediaObject mediaObject = mediaObjectRepository.save(
        MediaObject.createPending(
            tenantId,
            actorId,
            storageProperties.getBucket(),
            objectKey,
            request.filename(),
            contentType,
            sizeBytes
        )
    );
    outboxService.append(
        mediaObject.getTenantId(),
        "MediaObject",
        mediaObject.getId(),
        "MEDIA_UPLOAD_REQUESTED",
        null,
        mediaSnapshot(mediaObject)
    );

    PutObjectRequest putObjectRequest = PutObjectRequest.builder()
        .bucket(mediaObject.getBucket())
        .key(mediaObject.getObjectKey())
        .contentType(mediaObject.getContentType())
        .contentLength(mediaObject.getSizeBytes())
        .build();
    Duration duration = Duration.ofMinutes(storageProperties.getPresignDurationMinutes());
    PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(
        PutObjectPresignRequest.builder()
            .signatureDuration(duration)
            .putObjectRequest(putObjectRequest)
            .build()
    );

    return new PresignedUrlResponse(
        mediaObject.getId(),
        mediaObject.getBucket(),
        mediaObject.getObjectKey(),
        presigned.url().toString(),
        Instant.now().plus(duration)
    );
  }

  @Transactional
  public MediaObjectResponse confirmUpload(String mediaId) {
    MediaObject mediaObject = requireMedia(mediaId);
    requireMediaAccess(mediaObject);
    Map<String, Object> before = mediaSnapshot(mediaObject);

    HeadObjectResponse headObject = s3Client.headObject(HeadObjectRequest.builder()
        .bucket(mediaObject.getBucket())
        .key(mediaObject.getObjectKey())
        .build());

    Long actualSizeBytes = validateUploadSize(headObject.contentLength(), ErrorCode.CONFLICT);
    String actualContentType = validateContentType(headObject.contentType(), ErrorCode.CONFLICT);

    if (mediaObject.getSizeBytes() != null && !mediaObject.getSizeBytes().equals(actualSizeBytes)) {
      throw new DomainException(ErrorCode.CONFLICT, "Uploaded file size does not match expected size");
    }
    if (mediaObject.getContentType() != null
        && !mediaObject.getContentType().equals(actualContentType)) {
      throw new DomainException(ErrorCode.CONFLICT, "Uploaded file content type does not match expected type");
    }

    mediaObject.markUploaded();
    MediaObject saved = mediaObjectRepository.save(mediaObject);
    outboxService.append(
        saved.getTenantId(),
        "MediaObject",
        saved.getId(),
        "MEDIA_UPLOAD_CONFIRMED",
        before,
        mediaSnapshot(saved)
    );
    return MediaObjectResponse.from(saved);
  }

  @Transactional
  public InternalMediaUploadResponse uploadBytesInternal(InternalUploadBytesRequest request) {
    String tenantId = normalizeRequired(request.tenantId(), "tenantId", 26);
    String uploadedBy = RequestContext.normalize(request.uploadedBy());
    if (uploadedBy == null) {
      uploadedBy = requestAuditContext.actorId();
    }
    uploadedBy = normalizeRequired(uploadedBy, "uploadedBy", 100);
    byte[] decodedBytes = decodeBase64(request.bytes());
    String contentType = validateContentType(request.contentType(), ErrorCode.BAD_REQUEST);
    Long sizeBytes = validateUploadSize((long) decodedBytes.length, ErrorCode.BAD_REQUEST);
    String objectKey = buildObjectKey(tenantId, request.filename());

    MediaObject mediaObject = MediaObject.createPending(
        tenantId,
        uploadedBy,
        storageProperties.getBucket(),
        objectKey,
        request.filename(),
        contentType,
        sizeBytes
    );
    mediaObject.markUploaded();
    MediaObject saved = mediaObjectRepository.save(mediaObject);

    s3Client.putObject(
        PutObjectRequest.builder()
            .bucket(saved.getBucket())
            .key(saved.getObjectKey())
            .contentType(saved.getContentType())
            .contentLength(saved.getSizeBytes())
            .build(),
        RequestBody.fromBytes(decodedBytes)
    );

    outboxService.append(
        saved.getTenantId(),
        "MediaObject",
        saved.getId(),
        "MEDIA_UPLOAD_INTERNAL",
        null,
        mediaSnapshot(saved)
    );

    PresignedUrlResponse download = presignDownload(saved);
    return new InternalMediaUploadResponse(saved.getId(), download.url(), download.expiresAt());
  }

  @Transactional(readOnly = true)
  public PresignedUrlResponse presignDownload(String mediaId) {
    MediaObject mediaObject = requireMedia(mediaId);
    requireMediaAccess(mediaObject);
    return presignDownload(mediaObject);
  }

  @Transactional(readOnly = true)
  public PresignedUrlResponse presignDownloadInternal(String tenantId, String mediaId) {
    MediaObject mediaObject = mediaObjectRepository.findByTenantIdAndId(
            normalizeRequired(tenantId, "tenantId", 26),
            normalizeRequired(mediaId, "mediaId", 26)
        )
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Media object not found"));
    return presignDownload(mediaObject);
  }

  private PresignedUrlResponse presignDownload(MediaObject mediaObject) {
    if (!MediaObject.STATUS_UPLOADED.equals(mediaObject.getStatus())) {
      throw new DomainException(ErrorCode.CONFLICT, "Media object is not uploaded");
    }

    Duration duration = Duration.ofMinutes(storageProperties.getPresignDurationMinutes());
    PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(
        GetObjectPresignRequest.builder()
            .signatureDuration(duration)
            .getObjectRequest(GetObjectRequest.builder()
                .bucket(mediaObject.getBucket())
                .key(mediaObject.getObjectKey())
                .build())
            .build()
    );

    return new PresignedUrlResponse(
        mediaObject.getId(),
        mediaObject.getBucket(),
        mediaObject.getObjectKey(),
        presigned.url().toString(),
        Instant.now().plus(duration)
    );
  }

  @Transactional(readOnly = true)
  public MediaObject requireMedia(String mediaId) {
    return mediaObjectRepository.findByTenantIdAndId(currentActorService.tenantId(), mediaId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Media object not found"));
  }

  private void requireMediaAccess(MediaObject mediaObject) {
    String actorId = currentActorService.subject();
    if (mediaObject.getUploadedBy().equals(actorId)
        || currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION", "ACCOUNTING")) {
      return;
    }
    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  private String buildObjectKey(String tenantId, String filename) {
    String sanitizedFilename = filename.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
    String extensionSafe = sanitizedFilename.isBlank() ? "upload.bin" : sanitizedFilename;
    return "tenant/%s/media/%s/%s".formatted(
        tenantId.toLowerCase(Locale.ROOT),
        java.util.UUID.randomUUID(),
        extensionSafe
    );
  }

  private String validateContentType(String value, ErrorCode errorCode) {
    String contentType = normalizeContentType(value, errorCode);
    if (storageProperties.getAllowedContentTypes().isEmpty()) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Media contentType policy is not configured");
    }
    boolean allowed = storageProperties.getAllowedContentTypes().stream()
        .map(candidate -> normalizeContentType(candidate, ErrorCode.SERVICE_UNAVAILABLE))
        .anyMatch(contentType::equals);
    if (!allowed) {
      throw new DomainException(errorCode, "Unsupported media contentType");
    }
    return contentType;
  }

  private String normalizeContentType(String value, ErrorCode errorCode) {
    String normalized = normalizeRequired(value, "contentType", 100, errorCode).toLowerCase(Locale.ROOT);
    int parameterIndex = normalized.indexOf(';');
    if (parameterIndex >= 0) {
      normalized = normalized.substring(0, parameterIndex).trim();
    }
    if (normalized.isEmpty() || !normalized.matches("[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+")) {
      throw new DomainException(errorCode, "contentType must be a valid media type");
    }
    return normalized;
  }

  private Long validateUploadSize(Long sizeBytes, ErrorCode errorCode) {
    if (sizeBytes == null || sizeBytes <= 0) {
      throw new DomainException(errorCode, "sizeBytes must be greater than 0");
    }
    long maxFileSizeBytes = storageProperties.getMaxFileSizeBytes();
    if (maxFileSizeBytes <= 0) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Media max file size policy is not configured");
    }
    if (sizeBytes > maxFileSizeBytes) {
      throw new DomainException(errorCode, "Media file exceeds maximum allowed size");
    }
    return sizeBytes;
  }

  private Map<String, Object> mediaSnapshot(MediaObject mediaObject) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("uploadedBy", mediaObject.getUploadedBy());
    snapshot.put("bucket", mediaObject.getBucket());
    snapshot.put("objectKey", mediaObject.getObjectKey());
    snapshot.put("originalFilename", mediaObject.getOriginalFilename());
    snapshot.put("contentType", mediaObject.getContentType());
    snapshot.put("sizeBytes", mediaObject.getSizeBytes());
    snapshot.put("status", mediaObject.getStatus());
    snapshot.put("uploadedAt", mediaObject.getUploadedAt());
    return snapshot;
  }

  private byte[] decodeBase64(String value) {
    String normalized = normalizeRequired(value, "bytes", Integer.MAX_VALUE);
    try {
      return Base64.getDecoder().decode(normalized);
    } catch (IllegalArgumentException ex) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "bytes must be valid base64", ex);
    }
  }

  private String normalizeRequired(String value, String field, int maxLength) {
    return normalizeRequired(value, field, maxLength, ErrorCode.BAD_REQUEST);
  }

  private String normalizeRequired(String value, String field, int maxLength, ErrorCode errorCode) {
    if (value == null || value.trim().isEmpty()) {
      throw new DomainException(errorCode, field + " is required");
    }
    String trimmed = value.trim();
    if (trimmed.length() > maxLength) {
      throw new DomainException(errorCode, field + " exceeds max length");
    }
    return trimmed;
  }
}
