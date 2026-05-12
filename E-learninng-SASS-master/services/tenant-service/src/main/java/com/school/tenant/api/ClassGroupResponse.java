package com.school.tenant.api;

import com.school.tenant.domain.ClassGroup;
import java.time.Instant;

public record ClassGroupResponse(
    String id,
    String tenantId,
    String levelId,
    String name,
    Integer capacity,
    String room,
    Instant createdAt
) {
  public static ClassGroupResponse from(ClassGroup classGroup) {
    return new ClassGroupResponse(
        classGroup.getId(),
        classGroup.getTenantId(),
        classGroup.getLevelId(),
        classGroup.getName(),
        classGroup.getCapacity(),
        classGroup.getRoom(),
        classGroup.getCreatedAt()
    );
  }
}
