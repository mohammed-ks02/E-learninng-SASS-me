package com.school.finance.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public record RecordPaymentRequest(
    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.00", inclusive = false, message = "amount must be greater than 0.00")
    BigDecimal amount,
    @NotBlank(message = "currency is required")
    @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter uppercase code")
    String currency,
    @NotBlank(message = "method is required")
    @Size(max = 20, message = "method must not exceed 20 characters")
    String method,
    @Size(max = 100, message = "reference must not exceed 100 characters")
    String reference,
    @NotNull(message = "paidAt is required")
    Instant paidAt
) {
}
