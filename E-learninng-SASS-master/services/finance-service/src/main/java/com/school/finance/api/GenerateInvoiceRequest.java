package com.school.finance.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GenerateInvoiceRequest(
    @NotBlank(message = "studentId is required")
    @Size(max = 26, message = "studentId must not exceed 26 characters")
    String studentId,
    @NotBlank(message = "feePlanId is required")
    @Size(max = 26, message = "feePlanId must not exceed 26 characters")
    String feePlanId,
    @NotBlank(message = "parentId is required")
    @Size(max = 26, message = "parentId must not exceed 26 characters")
    String parentId,
    @Size(max = 100, message = "idempotencyKey must not exceed 100 characters")
    String idempotencyKey
) {
}
