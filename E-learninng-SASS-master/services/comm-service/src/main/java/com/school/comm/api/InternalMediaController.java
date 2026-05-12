package com.school.comm.api;

import com.school.comm.service.MediaService;
import com.school.web.InternalTenantClaimResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/media")
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@Tag(name = "Internal Media", description = "Trusted media operations")
public class InternalMediaController {
  private final MediaService mediaService;

  public InternalMediaController(MediaService mediaService) {
    this.mediaService = mediaService;
  }

  @PostMapping("/upload-bytes")
  @Operation(summary = "Upload media bytes directly through internal API")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Media uploaded"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Internal secret required")
  })
  public ResponseEntity<InternalMediaUploadResponse> uploadBytes(
      JwtAuthenticationToken auth,
      @Valid @RequestBody InternalUploadBytesRequest request
  ) {
    String tenantId = InternalTenantClaimResolver.requireMatchingTenant(auth, request.tenantId());
    return ResponseEntity.ok(mediaService.uploadBytesInternal(new InternalUploadBytesRequest(
        request.filename(),
        request.contentType(),
        request.bytes(),
        tenantId,
        request.uploadedBy()
    )));
  }

  @GetMapping("/{id}/presign-download")
  @Operation(summary = "Create trusted download URL")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Download URL returned"),
      @ApiResponse(responseCode = "403", description = "Internal secret required"),
      @ApiResponse(responseCode = "404", description = "Media not found")
  })
  public PresignedUrlResponse presignDownload(
      JwtAuthenticationToken auth,
      @PathVariable String id
  ) {
    String tenantId = InternalTenantClaimResolver.requireTenantId(auth);
    return mediaService.presignDownloadInternal(tenantId, id);
  }
}
