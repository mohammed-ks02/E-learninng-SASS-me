package com.school.comm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NotificationPreferenceRequest(
    @NotBlank(message = "eventType is required")
    @Size(max = 100, message = "eventType must not exceed 100 characters")
    String eventType,
    boolean inApp,
    boolean email,
    boolean sms
) {
}
