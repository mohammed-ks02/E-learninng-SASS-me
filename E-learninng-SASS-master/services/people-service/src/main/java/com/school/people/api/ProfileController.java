package com.school.people.api;

import com.school.core.paging.PageResult;
import com.school.people.service.ProfileService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/profiles")
@Tag(name = "Profiles", description = "People profiles management")
public class ProfileController {
  private static final String PROFILE_ADMIN_ACCESS = "hasAnyRole('SCHOOL_ADMIN','DIRECTION')";
  private static final String PROFILE_READ_UPDATE_ACCESS =
      "hasAnyRole('SCHOOL_ADMIN','DIRECTION','TEACHER','ACCOUNTING','PARENT','STUDENT')";

  private final ProfileService profileService;

  public ProfileController(ProfileService profileService) {
    this.profileService = profileService;
  }

  @PostMapping
  @PreAuthorize(PROFILE_ADMIN_ACCESS)
  @Operation(summary = "Create profile")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Profile created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<ProfileResponse> createProfile(@Valid @RequestBody CreateProfileRequest request) {
    ProfileResponse response = profileService.createProfile(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/{id}")
  @PreAuthorize(PROFILE_READ_UPDATE_ACCESS)
  @Operation(summary = "Get profile")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Profile returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Profile not found")
  })
  public ProfileResponse getProfile(@PathVariable String id) {
    return profileService.getProfile(id);
  }

  @PutMapping("/{id}")
  @PreAuthorize(PROFILE_READ_UPDATE_ACCESS)
  @Operation(summary = "Update profile")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Profile updated"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ProfileResponse updateProfile(
      @PathVariable String id,
      @Valid @RequestBody UpdateProfileRequest request
  ) {
    return profileService.updateProfile(id, request);
  }

  @GetMapping
  @PreAuthorize(PROFILE_ADMIN_ACCESS)
  @Operation(summary = "List profiles")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Profiles returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<ProfileResponse> listProfiles(
      @RequestParam(required = false) String role,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return profileService.listProfiles(role, page, size);
  }
}
