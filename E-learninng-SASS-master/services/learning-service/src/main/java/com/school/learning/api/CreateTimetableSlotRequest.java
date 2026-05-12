package com.school.learning.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;

public record CreateTimetableSlotRequest(
    @NotBlank(message = "academicYearId is required")
    String academicYearId,
    @NotBlank(message = "classGroupId is required")
    String classGroupId,
    @NotBlank(message = "subjectId is required")
    String subjectId,
    @NotBlank(message = "teacherId is required")
    String teacherId,
    @NotBlank(message = "dayOfWeek is required")
    String dayOfWeek,
    @NotNull(message = "startTime is required")
    LocalTime startTime,
    @NotNull(message = "endTime is required")
    LocalTime endTime,
    @Size(max = 50, message = "room must not exceed 50 characters")
    String room
) {
}
