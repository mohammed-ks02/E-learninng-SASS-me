package com.school.people.api;

import com.school.core.paging.PageResult;
import com.school.people.service.TeacherAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/teachers/{teacherId}/assignments")
@Tag(name = "Teacher Assignments", description = "Teacher assignment management")
public class TeacherAssignmentController {
  private static final String TEACHER_ASSIGNMENT_READ_ACCESS = "hasAnyRole('SCHOOL_ADMIN','DIRECTION','TEACHER')";

  private final TeacherAssignmentService teacherAssignmentService;

  public TeacherAssignmentController(TeacherAssignmentService teacherAssignmentService) {
    this.teacherAssignmentService = teacherAssignmentService;
  }

  @PostMapping
  @PreAuthorize("hasRole('SCHOOL_ADMIN')")
  @Operation(summary = "Assign teacher")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Teacher assigned"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<TeacherAssignmentResponse> assignTeacher(
      @PathVariable String teacherId,
      @Valid @RequestBody CreateTeacherAssignmentRequest request
  ) {
    TeacherAssignmentResponse response = teacherAssignmentService.assignTeacher(teacherId, request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @PreAuthorize(TEACHER_ASSIGNMENT_READ_ACCESS)
  @Operation(summary = "List teacher assignments")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Assignments returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<TeacherAssignmentResponse> listAssignments(
      @PathVariable String teacherId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return teacherAssignmentService.listAssignments(teacherId, page, size);
  }

  @DeleteMapping("/{assignmentId}")
  @PreAuthorize("hasRole('SCHOOL_ADMIN')")
  @Operation(summary = "Delete teacher assignment")
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "Assignment deleted"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Assignment not found")
  })
  public ResponseEntity<Void> deleteAssignment(
      @PathVariable String teacherId,
      @PathVariable String assignmentId
  ) {
    teacherAssignmentService.deleteAssignment(teacherId, assignmentId);
    return ResponseEntity.noContent().build();
  }
}
