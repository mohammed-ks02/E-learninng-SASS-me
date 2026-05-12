package com.school.learning.api;

import com.school.core.paging.PageResult;
import com.school.learning.service.AssessmentService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/assessments")
public class AssessmentController {
  private final AssessmentService assessmentService;

  public AssessmentController(AssessmentService assessmentService) {
    this.assessmentService = assessmentService;
  }

  @PostMapping
  @PreAuthorize("hasRole('TEACHER')")
  public ResponseEntity<AssessmentResponse> createAssessment(@Valid @RequestBody CreateAssessmentRequest request) {
    AssessmentResponse response = assessmentService.createAssessment(request);
    URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/assessments/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('TEACHER','SCHOOL_ADMIN')")
  public PageResult<AssessmentResponse> listAssessments(
      @RequestParam String classGroupId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return assessmentService.listAssessments(classGroupId, page, size);
  }

  @PostMapping("/{id}/grades/bulk")
  @PreAuthorize("hasRole('TEACHER')")
  public List<GradeResponse> upsertGrades(@PathVariable String id, @Valid @RequestBody BulkGradesRequest request) {
    return assessmentService.upsertGrades(id, request);
  }

  @GetMapping("/{id}/grades")
  @PreAuthorize("hasAnyRole('TEACHER','SCHOOL_ADMIN')")
  public PageResult<GradeResponse> listGrades(
      @PathVariable String id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return assessmentService.listGrades(id, page, size);
  }

  @PostMapping("/{id}/publish")
  @PreAuthorize("hasRole('TEACHER')")
  public AssessmentResponse publish(@PathVariable String id) {
    return assessmentService.publishAssessment(id);
  }
}
