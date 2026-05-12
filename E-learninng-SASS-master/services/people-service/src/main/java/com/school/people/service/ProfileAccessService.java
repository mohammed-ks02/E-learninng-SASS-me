package com.school.people.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.people.domain.Profile;
import org.springframework.stereotype.Component;

@Component
public class ProfileAccessService {
  private final CurrentActorService currentActorService;
  private final ParentAccessChecker parentAccessChecker;

  public ProfileAccessService(
      CurrentActorService currentActorService,
      ParentAccessChecker parentAccessChecker
  ) {
    this.currentActorService = currentActorService;
    this.parentAccessChecker = parentAccessChecker;
  }

  public boolean isAdmin() {
    return currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION");
  }

  public Profile currentProfile() {
    return currentActorService.currentProfile();
  }

  public void requireSelfOrAdmin(String profileId) {
    if (isAdmin()) {
      return;
    }

    if (!currentProfile().getId().equals(profileId)) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
    }
  }

  public void requireProfileReadAccess(String profileId) {
    if (isAdmin()) {
      return;
    }

    Profile current = currentProfile();
    if (current.getId().equals(profileId)) {
      return;
    }

    if ("PARENT".equals(current.getRole())
        && parentAccessChecker.canAccessChild(currentActorService.tenantId(), current.getId(), profileId)) {
      return;
    }

    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  public void requireTeacherSelfOrAdmin(String teacherProfileId) {
    if (isAdmin()) {
      return;
    }

    Profile current = currentProfile();
    if ("TEACHER".equals(current.getRole()) && current.getId().equals(teacherProfileId)) {
      return;
    }

    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  public void requireParentSelfOrAdmin(String parentProfileId) {
    if (isAdmin()) {
      return;
    }

    Profile current = currentProfile();
    if ("PARENT".equals(current.getRole()) && current.getId().equals(parentProfileId)) {
      return;
    }

    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }
}
