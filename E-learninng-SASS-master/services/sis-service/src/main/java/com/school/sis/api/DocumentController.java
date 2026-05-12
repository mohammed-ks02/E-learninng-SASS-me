package com.school.sis.api;

import com.school.sis.service.AdmissionDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/admissions/{admissionId}/documents")
@Tag(name = "Admission Documents", description = "Admission document management")
public class DocumentController {
  private final AdmissionDocumentService admissionDocumentService;

  public DocumentController(AdmissionDocumentService admissionDocumentService) {
    this.admissionDocumentService = admissionDocumentService;
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('PARENT','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Upload admission document")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Document uploaded"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<AdmissionDocumentResponse> uploadDocument(
      @PathVariable String admissionId,
      @Valid @RequestBody AdmissionDocumentRequest request
  ) {
    AdmissionDocumentResponse response = admissionDocumentService.addDocument(admissionId, request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('PARENT','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "List admission documents")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Documents returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<AdmissionDocumentResponse> listDocuments(
      @PathVariable String admissionId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return admissionDocumentService.listDocuments(admissionId, page, size);
  }
}
