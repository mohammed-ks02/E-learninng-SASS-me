package com.school.comm.api;

import com.school.comm.service.MediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/media")
@Tag(name = "Media", description = "Media upload and download workflow")
public class MediaController {
  private final MediaService mediaService;

  public MediaController(MediaService mediaService) {
    this.mediaService = mediaService;
  }

  @PostMapping("/presign-upload")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Create upload URL")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Upload URL returned"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<PresignedUrlResponse> presignUpload(@Valid @RequestBody PresignUploadRequest request) {
    return ResponseEntity.ok(mediaService.presignUpload(request));
  }

  @PatchMapping("/{id}/confirm")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Confirm media upload")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Media upload confirmed"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Media not found")
  })
  public MediaObjectResponse confirmUpload(@PathVariable String id) {
    return mediaService.confirmUpload(id);
  }

  @GetMapping("/{id}/presign-download")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Create download URL")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Download URL returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Media not found")
  })
  public PresignedUrlResponse presignDownload(@PathVariable String id) {
    return mediaService.presignDownload(id);
  }
}
