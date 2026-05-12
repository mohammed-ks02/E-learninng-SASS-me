package com.school.people.api;

import com.school.people.repository.ParentStudentLinkRepository;
import com.school.web.InternalTenantClaimResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/parents")
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@Tag(name = "Internal Parents", description = "Trusted parent-child lookups")
public class InternalParentChildrenController {
  private final ParentStudentLinkRepository parentStudentLinkRepository;

  public InternalParentChildrenController(ParentStudentLinkRepository parentStudentLinkRepository) {
    this.parentStudentLinkRepository = parentStudentLinkRepository;
  }

  @GetMapping("/{parentId}/children")
  @Operation(summary = "List children linked to a parent")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Children returned"),
      @ApiResponse(responseCode = "403", description = "Internal secret required")
  })
  public InternalParentChildrenResponse listChildren(
      JwtAuthenticationToken auth,
      @PathVariable String parentId
  ) {
    String tenantId = InternalTenantClaimResolver.requireTenantId(auth);
    List<String> studentIds = parentStudentLinkRepository.findAllByTenantIdAndParentIdOrderByCreatedAtAsc(
            tenantId,
            parentId
        ).stream()
        .map(link -> link.getStudentId())
        .toList();
    return new InternalParentChildrenResponse(tenantId, parentId, studentIds);
  }

  public record InternalParentChildrenResponse(String tenantId, String parentId, List<String> studentIds) {
  }
}
