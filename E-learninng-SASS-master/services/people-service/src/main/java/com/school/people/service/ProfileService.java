package com.school.people.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.people.api.CreateProfileRequest;
import com.school.people.api.ProfileResponse;
import com.school.people.api.UpdateProfileRequest;
import com.school.people.domain.Profile;
import com.school.people.repository.ProfileRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {
  private static final Set<String> ALLOWED_ROLES =
      Set.of("SCHOOL_ADMIN", "DIRECTION", "TEACHER", "ACCOUNTING", "PARENT", "STUDENT");
  private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "INACTIVE", "SUSPENDED");

  private final ProfileRepository profileRepository;
  private final CurrentActorService currentActorService;
  private final ProfileAccessService profileAccessService;
  private final OutboxService outboxService;

  public ProfileService(
      ProfileRepository profileRepository,
      CurrentActorService currentActorService,
      ProfileAccessService profileAccessService,
      OutboxService outboxService
  ) {
    this.profileRepository = profileRepository;
    this.currentActorService = currentActorService;
    this.profileAccessService = profileAccessService;
    this.outboxService = outboxService;
  }

  @Transactional
  public ProfileResponse createProfile(CreateProfileRequest request) {
    String tenantId = currentActorService.tenantId();
    String keycloakUserId = requiredText(request.keycloakUserId(), "keycloakUserId");
    profileRepository.findByTenantIdAndKeycloakUserId(tenantId, keycloakUserId).ifPresent(existing -> {
      throw new DomainException(ErrorCode.CONFLICT, "Profile already exists for keycloak user");
    });

    Profile saved = profileRepository.save(
        Profile.create(
            tenantId,
            keycloakUserId,
            normalizeRole(request.role()),
            request.firstName(),
            request.lastName(),
            request.email(),
            request.phone(),
            request.avatarMediaId(),
            normalizeStatus(request.status(), "ACTIVE")
        )
    );
    outboxService.append(tenantId, "Profile", saved.getId(), "PROFILE_CREATED", null, profileSnapshot(saved));
    return ProfileResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public ProfileResponse getProfile(String profileId) {
    Profile profile = requireProfile(profileId);
    profileAccessService.requireProfileReadAccess(profileId);
    return ProfileResponse.from(profile);
  }

  @Transactional
  public ProfileResponse updateProfile(String profileId, UpdateProfileRequest request) {
    Profile profile = requireProfile(profileId);
    profileAccessService.requireSelfOrAdmin(profileId);
    Map<String, Object> before = profileSnapshot(profile);

    String status = request.status();
    if (status != null && !profileAccessService.isAdmin()) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Only admin can change profile status");
    }

    profile.update(
        request.firstName(),
        request.lastName(),
        request.email(),
        request.phone(),
        request.avatarMediaId(),
        status == null ? null : normalizeStatus(status, null)
    );
    Profile saved = profileRepository.save(profile);
    outboxService.append(
        saved.getTenantId(),
        "Profile",
        saved.getId(),
        "PROFILE_UPDATED",
        before,
        profileSnapshot(saved)
    );
    return ProfileResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<ProfileResponse> listProfiles(String role, int page, int size) {
    String tenantId = currentActorService.tenantId();
    if (role == null || role.isBlank()) {
      return PageResult.from(
          profileRepository.findAllByTenantId(
              tenantId,
              pageRequest(page, size)
          ),
          ProfileResponse::from
      );
    }
    return PageResult.from(
        profileRepository.findAllByTenantIdAndRole(
            tenantId,
            normalizeRole(role),
            pageRequest(page, size)
        ),
        ProfileResponse::from
    );
  }

  @Transactional(readOnly = true)
  public Profile requireProfile(String profileId) {
    return profileRepository.findByTenantIdAndId(currentActorService.tenantId(), profileId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Profile not found"));
  }

  private String normalizeRole(String role) {
    String normalized = requiredText(role, "role").toUpperCase(Locale.ROOT);
    if (!ALLOWED_ROLES.contains(normalized)) {
      throw validationError("role", "Unsupported role");
    }
    return normalized;
  }

  private String normalizeStatus(String status, String defaultValue) {
    if (status == null || status.isBlank()) {
      return defaultValue;
    }
    String normalized = status.trim().toUpperCase(Locale.ROOT);
    if (!ALLOWED_STATUSES.contains(normalized)) {
      throw validationError("status", "Unsupported status");
    }
    return normalized;
  }

  private String requiredText(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw validationError(field, field + " is required");
    }
    return value.trim();
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }

  private PageRequest pageRequest(int page, int size) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0) {
      throw validationError("size", "size must be greater than 0");
    }
    if (size > 100) {
      throw validationError("size", "Max page size is 100");
    }
    return PageRequest.of(
        page,
        size,
        Sort.by(Sort.Direction.ASC, "lastName").and(Sort.by(Sort.Direction.ASC, "firstName"))
    );
  }

  private Map<String, Object> profileSnapshot(Profile profile) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", profile.getId());
    snapshot.put("tenantId", profile.getTenantId());
    snapshot.put("keycloakUserId", profile.getKeycloakUserId());
    snapshot.put("role", profile.getRole());
    snapshot.put("firstName", profile.getFirstName());
    snapshot.put("lastName", profile.getLastName());
    snapshot.put("email", profile.getEmail());
    snapshot.put("phone", profile.getPhone());
    snapshot.put("avatarMediaId", profile.getAvatarMediaId());
    snapshot.put("status", profile.getStatus());
    snapshot.put("createdAt", profile.getCreatedAt());
    snapshot.put("updatedAt", profile.getUpdatedAt());
    return snapshot;
  }
}
