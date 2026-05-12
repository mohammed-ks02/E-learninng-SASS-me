package com.school.tenant.api;

import com.school.tenant.domain.Level;
import java.time.Instant;

public record LevelResponse(
    String id,
    String tenantId,
    String academicYearId,
    String name,
    int orderIndex,
    Instant createdAt
) {
  public static LevelResponse from(Level level) {
    return new LevelResponse(
        level.getId(),
        level.getTenantId(),
        level.getAcademicYearId(),
        level.getName(),
        level.getOrderIndex(),
        level.getCreatedAt()
    );
  }
}
