package com.school.people.api;

import com.school.people.domain.ParentStudentLink;
import java.time.Instant;

public record ParentStudentLinkResponse(
    String id,
    String tenantId,
    String parentId,
    String studentId,
    String relationship,
    Instant createdAt
) {
  public static ParentStudentLinkResponse from(ParentStudentLink link) {
    return new ParentStudentLinkResponse(
        link.getId(),
        link.getTenantId(),
        link.getParentId(),
        link.getStudentId(),
        link.getRelationship(),
        link.getCreatedAt()
    );
  }
}
