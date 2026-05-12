package com.school.comm.api;

import com.school.comm.domain.NotificationPreference;

public record NotificationPreferenceResponse(
    String id,
    String tenantId,
    String userId,
    String eventType,
    boolean inApp,
    boolean email,
    boolean sms
) {
  public static NotificationPreferenceResponse from(NotificationPreference preference) {
    return new NotificationPreferenceResponse(
        preference.getId(),
        preference.getTenantId(),
        preference.getUserId(),
        preference.getEventType(),
        preference.isInApp(),
        preference.isEmail(),
        preference.isSms()
    );
  }
}
