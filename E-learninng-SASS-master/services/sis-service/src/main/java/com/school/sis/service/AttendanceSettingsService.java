package com.school.sis.service;

import org.springframework.stereotype.Service;

@Service
public class AttendanceSettingsService {
  private static final int DEFAULT_THRESHOLD = 5;
  private static final String THRESHOLD_KEY = "attendance.alert.threshold";

  private final TenantSettingsClient tenantSettingsClient;
  private final RequestAuditContext requestAuditContext;

  public AttendanceSettingsService(
      TenantSettingsClient tenantSettingsClient,
      RequestAuditContext requestAuditContext
  ) {
    this.tenantSettingsClient = tenantSettingsClient;
    this.requestAuditContext = requestAuditContext;
  }

  public int resolveAlertThreshold(String tenantId) {
    String rawValue = tenantSettingsClient.resolveSettingValue(
        tenantId,
        THRESHOLD_KEY,
        requestAuditContext.correlationId()
    );
    if (rawValue == null || rawValue.isBlank()) {
      return DEFAULT_THRESHOLD;
    }

    try {
      int threshold = Integer.parseInt(rawValue.trim());
      return threshold > 0 ? threshold : DEFAULT_THRESHOLD;
    } catch (NumberFormatException ex) {
      return DEFAULT_THRESHOLD;
    }
  }
}
