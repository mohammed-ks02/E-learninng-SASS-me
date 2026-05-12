package com.school.sis.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BulkAttendanceMarkRequest(
    @NotEmpty(message = "records must contain at least one item") List<@Valid AttendanceMarkRequest> records
) {
}
