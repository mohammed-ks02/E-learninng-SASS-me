package com.school.sis.api;

import com.school.sis.service.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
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
@RequestMapping("/attendance")
@Tag(name = "Attendance", description = "Attendance session and record management")
public class AttendanceController {
  private final AttendanceService attendanceService;

  public AttendanceController(AttendanceService attendanceService) {
    this.attendanceService = attendanceService;
  }

  @PostMapping("/sessions")
  @PreAuthorize("hasRole('TEACHER')")
  @Operation(summary = "Create attendance session")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Attendance session created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<AttendanceSessionResponse> createSession(@Valid @RequestBody CreateAttendanceSessionRequest request) {
    AttendanceSessionResponse response = attendanceService.createSession(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @PostMapping("/sessions/{id}/records")
  @PreAuthorize("hasRole('TEACHER')")
  @Operation(summary = "Bulk mark attendance")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Attendance records saved"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public List<AttendanceRecordResponse> bulkMarkAttendance(
      @PathVariable String id,
      @Valid @RequestBody BulkAttendanceMarkRequest request
  ) {
    return attendanceService.bulkMarkAttendance(id, request);
  }

  @PatchMapping("/sessions/{id}/close")
  @PreAuthorize("hasRole('TEACHER')")
  @Operation(summary = "Close attendance session")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Attendance session closed"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Attendance session not found")
  })
  public AttendanceSessionResponse closeSession(@PathVariable String id) {
    return attendanceService.closeSession(id);
  }

  @GetMapping("/sessions")
  @PreAuthorize("hasAnyRole('TEACHER','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "List attendance sessions")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Attendance sessions returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<AttendanceSessionResponse> listSessions(
      @RequestParam(required = false) String classGroupId,
      @RequestParam(required = false) LocalDate date,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return attendanceService.listSessions(classGroupId, date, page, size);
  }

  @GetMapping("/sessions/{id}/records")
  @PreAuthorize("hasAnyRole('TEACHER','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "List attendance records for a session")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Attendance records returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Attendance session not found")
  })
  public PageResponse<AttendanceRecordResponse> getSessionRecords(
      @PathVariable String id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return attendanceService.getSessionRecords(id, page, size);
  }

  @GetMapping("/students/{studentId}/summary")
  @PreAuthorize("hasAnyRole('PARENT','TEACHER','SCHOOL_ADMIN','DIRECTION')")
  @Operation(summary = "Get student attendance summary")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Attendance summary returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Student not found")
  })
  public StudentAttendanceSummaryResponse getStudentSummary(@PathVariable String studentId) {
    return attendanceService.getStudentSummary(studentId);
  }
}
