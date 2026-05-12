package com.school.tenant.api;

import com.school.core.paging.PageResult;
import com.school.tenant.service.AcademicStructureService;
import com.school.tenant.service.TenantContextGuard;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@PreAuthorize("hasRole('SCHOOL_ADMIN')")
@Tag(name = "Academic Structure", description = "Academic years, levels, classes, and subjects")
public class AcademicStructureController {
  private final AcademicStructureService academicStructureService;
  private final TenantContextGuard tenantContextGuard;

  public AcademicStructureController(
      AcademicStructureService academicStructureService,
      TenantContextGuard tenantContextGuard
  ) {
    this.academicStructureService = academicStructureService;
    this.tenantContextGuard = tenantContextGuard;
  }

  @PostMapping("/academic-years")
  @Operation(summary = "Create academic year")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Academic year created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<AcademicYearResponse> createAcademicYear(
      @Valid @RequestBody CreateAcademicYearRequest request
  ) {
    AcademicYearResponse response = academicStructureService.createAcademicYear(
        tenantContextGuard.currentTenantId(),
        request
    );
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/academic-years")
  @Operation(summary = "List academic years")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Academic years returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<AcademicYearResponse> listAcademicYears(
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return academicStructureService.listAcademicYears(tenantContextGuard.currentTenantId(), page, size);
  }

  @PostMapping("/academic-years/{yearId}/levels")
  @Operation(summary = "Create level")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Level created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<LevelResponse> createLevel(
      @PathVariable String yearId,
      @Valid @RequestBody CreateLevelRequest request
  ) {
    LevelResponse response = academicStructureService.createLevel(tenantContextGuard.currentTenantId(), yearId, request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/academic-years/{yearId}/levels")
  @Operation(summary = "List levels for an academic year")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Levels returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<LevelResponse> listLevels(
      @PathVariable String yearId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return academicStructureService.listLevels(tenantContextGuard.currentTenantId(), yearId, page, size);
  }

  @PostMapping("/levels/{levelId}/classes")
  @Operation(summary = "Create class group")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Class group created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<ClassGroupResponse> createClassGroup(
      @PathVariable String levelId,
      @Valid @RequestBody CreateClassGroupRequest request
  ) {
    ClassGroupResponse response = academicStructureService.createClassGroup(
        tenantContextGuard.currentTenantId(),
        levelId,
        request
    );
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/levels/{levelId}/classes")
  @Operation(summary = "List class groups for a level")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Class groups returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<ClassGroupResponse> listClassGroups(
      @PathVariable String levelId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return academicStructureService.listClassGroups(tenantContextGuard.currentTenantId(), levelId, page, size);
  }

  @PostMapping("/academic-years/{yearId}/subjects")
  @Operation(summary = "Create subject")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Subject created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<SubjectResponse> createSubject(
      @PathVariable String yearId,
      @Valid @RequestBody CreateSubjectRequest request
  ) {
    SubjectResponse response = academicStructureService.createSubject(
        tenantContextGuard.currentTenantId(),
        yearId,
        request
    );
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/academic-years/{yearId}/subjects")
  @Operation(summary = "List subjects for an academic year")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Subjects returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<SubjectResponse> listSubjects(
      @PathVariable String yearId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return academicStructureService.listSubjects(tenantContextGuard.currentTenantId(), yearId, page, size);
  }
}
