package com.school.sis.api;

import com.school.sis.service.AdmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/admissions")
@Tag(name = "Admissions", description = "Admission workflow management")
public class AdmissionController {
  private final AdmissionService admissionService;

  public AdmissionController(AdmissionService admissionService) {
    this.admissionService = admissionService;
  }

  @PostMapping
  @PreAuthorize("hasRole('PARENT')")
  @Operation(summary = "Submit admission")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Admission submitted"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<AdmissionResponse> submitAdmission(@Valid @RequestBody SubmitAdmissionRequest request) {
    AdmissionResponse response = admissionService.submitAdmission(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('PARENT','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Get admission")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Admission returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Admission not found")
  })
  public AdmissionResponse getAdmission(@PathVariable String id) {
    return admissionService.getAdmission(id);
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "List admissions")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Admissions returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<AdmissionResponse> listAdmissions(
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "submittedAt,desc") String sort
  ) {
    return admissionService.listAdmissions(status, page, size, sort);
  }

  @PatchMapping("/{id}/review")
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Mark admission under review")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Admission updated"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Admission not found")
  })
  public AdmissionResponse reviewAdmission(@PathVariable String id) {
    return admissionService.reviewAdmission(id);
  }

  @PostMapping("/{id}/approve")
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Approve admission")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Admission approved"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public StudentResponse approveAdmission(
      @PathVariable String id,
      @Valid @RequestBody(required = false) ApproveAdmissionRequest request
  ) {
    ApproveAdmissionRequest normalizedRequest =
        request == null ? new ApproveAdmissionRequest(null, null, null) : request;
    return admissionService.approveAdmission(id, normalizedRequest);
  }

  @PostMapping("/{id}/reject")
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Reject admission")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Admission rejected"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public AdmissionResponse rejectAdmission(
      @PathVariable String id,
      @Valid @RequestBody RejectAdmissionRequest request
  ) {
    return admissionService.rejectAdmission(id, request);
  }
}
