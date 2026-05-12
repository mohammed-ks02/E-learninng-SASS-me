package com.school.people.api;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.people.domain.Profile;
import com.school.people.repository.ProfileRepository;
import com.school.web.InternalTenantClaimResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/actors")
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@Tag(name = "Internal Actors", description = "Trusted actor lookups by JWT subject")
public class InternalActorProfileController {
  private final ProfileRepository profileRepository;

  public InternalActorProfileController(ProfileRepository profileRepository) {
    this.profileRepository = profileRepository;
  }

  @GetMapping("/{actorId}")
  @Operation(summary = "Resolve a tenant actor by JWT subject")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Actor returned"),
      @ApiResponse(responseCode = "403", description = "Internal secret required"),
      @ApiResponse(responseCode = "404", description = "Actor not found")
  })
  public InternalActorProfileResponse getActor(
      JwtAuthenticationToken auth,
      @PathVariable String actorId
  ) {
    String tenantId = InternalTenantClaimResolver.requireTenantId(auth);
    Profile profile = profileRepository.findByTenantIdAndKeycloakUserId(tenantId, actorId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Actor not found"));
    return new InternalActorProfileResponse(
        profile.getTenantId(),
        profile.getKeycloakUserId(),
        profile.getId(),
        profile.getRole()
    );
  }

  public record InternalActorProfileResponse(String tenantId, String actorId, String profileId, String role) {
  }
}
