package com.school.finance.api;

import com.school.core.paging.PageResult;
import com.school.finance.service.FeePlanService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/fee-plans")
@PreAuthorize("hasAnyRole('SCHOOL_ADMIN','ACCOUNTING')")
@Tag(name = "Fee Plans", description = "Fee plan management")
public class FeePlanController {
  private final FeePlanService feePlanService;

  public FeePlanController(FeePlanService feePlanService) {
    this.feePlanService = feePlanService;
  }

  @PostMapping
  @Operation(summary = "Create fee plan")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Fee plan created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<FeePlanResponse> createFeePlan(@Valid @RequestBody CreateFeePlanRequest request) {
    FeePlanResponse response = feePlanService.createFeePlan(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @Operation(summary = "List fee plans")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Fee plans returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<FeePlanResponse> listFeePlans(
      @RequestParam(required = false) String academicYearId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return feePlanService.listFeePlans(academicYearId, page, size);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Get fee plan")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Fee plan returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Fee plan not found")
  })
  public FeePlanResponse getFeePlan(@PathVariable String id) {
    return feePlanService.getFeePlan(id);
  }
}
