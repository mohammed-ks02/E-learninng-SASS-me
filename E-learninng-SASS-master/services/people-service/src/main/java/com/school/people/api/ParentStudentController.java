package com.school.people.api;

import com.school.core.paging.PageResult;
import com.school.people.service.ParentStudentService;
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
@RequestMapping("/parents/{parentId}/children")
@Tag(name = "Parent-Student Links", description = "Parent and student relationship management")
public class ParentStudentController {
  private static final String PARENT_CHILDREN_READ_ACCESS = "hasAnyRole('SCHOOL_ADMIN','DIRECTION','PARENT')";

  private final ParentStudentService parentStudentService;

  public ParentStudentController(ParentStudentService parentStudentService) {
    this.parentStudentService = parentStudentService;
  }

  @PostMapping("/{studentId}")
  @PreAuthorize("hasRole('SCHOOL_ADMIN')")
  @Operation(summary = "Link parent to student")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Parent linked to student"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<ParentStudentLinkResponse> linkParentToStudent(
      @PathVariable String parentId,
      @PathVariable String studentId,
      @Valid @RequestBody(required = false) CreateParentStudentLinkRequest request
  ) {
    CreateParentStudentLinkRequest normalizedRequest =
        request == null ? new CreateParentStudentLinkRequest(null) : request;
    ParentStudentLinkResponse response = parentStudentService.linkParentToStudent(
        parentId,
        studentId,
        normalizedRequest
    );
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @PreAuthorize(PARENT_CHILDREN_READ_ACCESS)
  @Operation(summary = "List children for a parent")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Children returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<ProfileResponse> listChildren(
      @PathVariable String parentId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return parentStudentService.listChildren(parentId, page, size);
  }
}
