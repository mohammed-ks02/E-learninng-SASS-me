package com.school.people.api;

import com.school.people.domain.Profile;
import java.time.Instant;

public record ProfileResponse(
    String id,
    String tenantId,
    String keycloakUserId,
    String role,
    String firstName,
    String lastName,
    String email,
    String phone,
    String avatarMediaId,
    String status,
    Instant createdAt,
    Instant updatedAt
) {
  public static ProfileResponse from(Profile profile) {
    return new ProfileResponse(
        profile.getId(),
        profile.getTenantId(),
        profile.getKeycloakUserId(),
        profile.getRole(),
        profile.getFirstName(),
        profile.getLastName(),
        profile.getEmail(),
        profile.getPhone(),
        profile.getAvatarMediaId(),
        profile.getStatus(),
        profile.getCreatedAt(),
        profile.getUpdatedAt()
    );
  }
}
