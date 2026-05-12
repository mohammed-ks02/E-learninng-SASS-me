package com.school.learning.api;

import com.school.learning.domain.TimetableSlot;
import java.time.Instant;
import java.time.LocalTime;

public record TimetableSlotResponse(
    String id,
    String tenantId,
    String academicYearId,
    String classGroupId,
    String subjectId,
    String teacherId,
    String dayOfWeek,
    LocalTime startTime,
    LocalTime endTime,
    String room,
    Instant createdAt
) {
  public static TimetableSlotResponse from(TimetableSlot slot) {
    return new TimetableSlotResponse(
        slot.getId(),
        slot.getTenantId(),
        slot.getAcademicYearId(),
        slot.getClassGroupId(),
        slot.getSubjectId(),
        slot.getTeacherId(),
        slot.getDayOfWeek(),
        slot.getStartTime(),
        slot.getEndTime(),
        slot.getRoom(),
        slot.getCreatedAt()
    );
  }
}
