package com.school.sis.api;

import com.school.sis.domain.AttendanceRecord;
import java.time.Instant;
import java.time.LocalDate;

public record AttendanceRecordResponse(
    String id,
    String tenantId,
    String sessionId,
    String studentId,
    String status,
    String reason,
    String mediaId,
    String markedBy,
    Instant markedAt,
    LocalDate sessionDate
) {
  public static AttendanceRecordResponse from(AttendanceRecord record, LocalDate sessionDate) {
    return new AttendanceRecordResponse(
        record.getId(),
        record.getTenantId(),
        record.getSessionId(),
        record.getStudentId(),
        record.getStatus(),
        record.getReason(),
        record.getMediaId(),
        record.getMarkedBy(),
        record.getMarkedAt(),
        sessionDate
    );
  }
}
