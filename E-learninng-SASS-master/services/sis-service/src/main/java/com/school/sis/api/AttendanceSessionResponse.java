package com.school.sis.api;

import com.school.sis.domain.AttendanceSession;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record AttendanceSessionResponse(
    String id,
    String tenantId,
    String classGroupId,
    String subjectId,
    String teacherId,
    LocalDate sessionDate,
    LocalTime startTime,
    LocalTime endTime,
    String status,
    Instant createdAt
) {
  public static AttendanceSessionResponse from(AttendanceSession session) {
    return new AttendanceSessionResponse(
        session.getId(),
        session.getTenantId(),
        session.getClassGroupId(),
        session.getSubjectId(),
        session.getTeacherId(),
        session.getSessionDate(),
        session.getStartTime(),
        session.getEndTime(),
        session.getStatus(),
        session.getCreatedAt()
    );
  }
}
