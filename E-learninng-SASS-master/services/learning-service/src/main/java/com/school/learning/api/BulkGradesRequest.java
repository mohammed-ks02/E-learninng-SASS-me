package com.school.learning.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BulkGradesRequest(
    @NotEmpty(message = "grades must not be empty")
    List<@Valid GradeEntryRequest> grades
) {
}
