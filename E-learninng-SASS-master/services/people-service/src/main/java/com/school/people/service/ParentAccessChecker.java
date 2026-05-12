package com.school.people.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.people.repository.ParentStudentLinkRepository;
import org.springframework.stereotype.Component;

@Component
public class ParentAccessChecker {
  private final ParentStudentLinkRepository parentStudentLinkRepository;

  public ParentAccessChecker(ParentStudentLinkRepository parentStudentLinkRepository) {
    this.parentStudentLinkRepository = parentStudentLinkRepository;
  }

  public boolean canAccessChild(String tenantId, String parentProfileId, String studentProfileId) {
    return parentStudentLinkRepository.existsByTenantIdAndParentIdAndStudentId(tenantId, parentProfileId, studentProfileId);
  }

  public void requireLinkedChild(String tenantId, String parentProfileId, String studentProfileId) {
    if (!canAccessChild(tenantId, parentProfileId, studentProfileId)) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Parent can only access linked children");
    }
  }
}
