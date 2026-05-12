package com.school.sis.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record CreateAttendanceSessionRequest(
    @NotBlank(message = "classGroupId is required")
    @Size(max = 26, message = "classGroupId must not exceed 26 characters")
    String classGroupId,
    @Size(max = 26, message = "subjectId must not exceed 26 characters")
    String subjectId,
    @NotNull(message = "sessionDate is required")
    LocalDate sessionDate,
    LocalTime startTime,
    LocalTime endTime
) {
}
