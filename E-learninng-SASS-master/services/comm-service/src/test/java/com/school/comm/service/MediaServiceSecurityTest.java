package com.school.comm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.school.comm.api.PresignUploadRequest;
import com.school.comm.api.PresignedUrlResponse;
import com.school.comm.config.StorageProperties;
import com.school.comm.domain.MediaObject;
import com.school.comm.repository.MediaObjectRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

@ExtendWith(MockitoExtension.class)
class MediaServiceSecurityTest {
  private static final String TENANT_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
  private static final String UPLOADER_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAW";

  @Mock
  private MediaObjectRepository mediaObjectRepository;

  @Mock
  private CurrentActorService currentActorService;

  @Mock
  private S3Presigner s3Presigner;

  @Mock
  private S3Client s3Client;

  @Mock
  private OutboxService outboxService;

  @Mock
  private RequestAuditContext requestAuditContext;

  private StorageProperties storageProperties;
  private MediaService mediaService;

  @BeforeEach
  void setUp() {
    storageProperties = new StorageProperties();
    storageProperties.setBucket("school-media");
    storageProperties.setAllowedContentTypes(new LinkedHashSet<>(List.of("application/pdf", "image/png")));
    storageProperties.setMaxFileSizeBytes(8L);

    mediaService = new MediaService(
        mediaObjectRepository,
        currentActorService,
        storageProperties,
        s3Presigner,
        s3Client,
        outboxService,
        requestAuditContext
    );
  }

  @Test
  void presignUploadRejectsUnsupportedContentType() {
    DomainException exception = catchThrowableOfType(
        () -> mediaService.presignUpload(new PresignUploadRequest("payload.html", "text/html", 1L)),
        DomainException.class
    );

    assertThat(exception.getCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    assertThat(exception).hasMessage("Unsupported media contentType");
    verifyNoInteractions(mediaObjectRepository, s3Presigner, s3Client, outboxService);
  }

  @Test
  void presignUploadRejectsOversizedFile() {
    DomainException exception = catchThrowableOfType(
        () -> mediaService.presignUpload(new PresignUploadRequest("report.pdf", "application/pdf", 9L)),
        DomainException.class
    );

    assertThat(exception.getCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    assertThat(exception).hasMessage("Media file exceeds maximum allowed size");
    verifyNoInteractions(mediaObjectRepository, s3Presigner, s3Client, outboxService);
  }

  @Test
  void presignDownloadRejectsNonOwnerWithoutPrivilegedRole() {
    MediaObject mediaObject = uploadedMedia(UPLOADER_ID);
    when(currentActorService.tenantId()).thenReturn(TENANT_ID);
    when(currentActorService.subject()).thenReturn("01ARZ3NDEKTSV4RRFFQ69G5FZZ");
    when(currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION", "ACCOUNTING")).thenReturn(false);
    when(mediaObjectRepository.findByTenantIdAndId(TENANT_ID, mediaObject.getId()))
        .thenReturn(Optional.of(mediaObject));

    DomainException exception = catchThrowableOfType(
        () -> mediaService.presignDownload(mediaObject.getId()),
        DomainException.class
    );

    assertThat(exception.getCode()).isEqualTo(ErrorCode.FORBIDDEN);
    assertThat(exception).hasMessage("Access denied");
    verifyNoInteractions(s3Presigner, s3Client, outboxService);
  }

  @Test
  void presignDownloadAllowsUploader() throws Exception {
    MediaObject mediaObject = uploadedMedia(UPLOADER_ID);
    PresignedGetObjectRequest getRequest = org.mockito.Mockito.mock(PresignedGetObjectRequest.class);
    when(getRequest.url()).thenReturn(new URL("http://localhost:9000/download"));
    when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getRequest);
    when(currentActorService.tenantId()).thenReturn(TENANT_ID);
    when(currentActorService.subject()).thenReturn(UPLOADER_ID);
    when(mediaObjectRepository.findByTenantIdAndId(TENANT_ID, mediaObject.getId()))
        .thenReturn(Optional.of(mediaObject));

    PresignedUrlResponse response = mediaService.presignDownload(mediaObject.getId());

    assertThat(response.mediaId()).isEqualTo(mediaObject.getId());
    assertThat(response.url()).isEqualTo("http://localhost:9000/download");
  }

  @Test
  void presignDownloadInternalAllowsTrustedServiceWithinTenant() throws Exception {
    MediaObject mediaObject = uploadedMedia(UPLOADER_ID);
    PresignedGetObjectRequest getRequest = org.mockito.Mockito.mock(PresignedGetObjectRequest.class);
    when(getRequest.url()).thenReturn(new URL("http://localhost:9000/internal-download"));
    when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getRequest);
    when(mediaObjectRepository.findByTenantIdAndId(TENANT_ID, mediaObject.getId()))
        .thenReturn(Optional.of(mediaObject));

    PresignedUrlResponse response = mediaService.presignDownloadInternal(TENANT_ID, mediaObject.getId());

    assertThat(response.mediaId()).isEqualTo(mediaObject.getId());
    assertThat(response.url()).isEqualTo("http://localhost:9000/internal-download");
  }

  private MediaObject uploadedMedia(String uploadedBy) {
    MediaObject mediaObject = MediaObject.createPending(
        TENANT_ID,
        uploadedBy,
        "school-media",
        "tenant/%s/media/object/report.pdf".formatted(TENANT_ID.toLowerCase(java.util.Locale.ROOT)),
        "report.pdf",
        "application/pdf",
        8L
    );
    mediaObject.markUploaded();
    return mediaObject;
  }
}
