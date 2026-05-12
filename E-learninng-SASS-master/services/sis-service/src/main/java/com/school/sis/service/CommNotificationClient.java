package com.school.sis.service;

import com.school.core.constants.HeaderNames;
import com.school.web.InternalServiceTokenProvider;
import com.school.web.RequestContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CommNotificationClient {
  private static final Logger LOG = LoggerFactory.getLogger(CommNotificationClient.class);

  private final RestClient restClient;
  private final InternalServiceTokenProvider tokenProvider;
  private final boolean enabled;

  public CommNotificationClient(
      RestClient.Builder restClientBuilder,
      InternalServiceTokenProvider tokenProvider,
      @Value("${school.comm.client.base-url:http://localhost:8086}") String baseUrl,
      @Value("${school.comm.client.enabled:true}") boolean enabled
  ) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.tokenProvider = tokenProvider;
    this.enabled = enabled;
  }

  public void sendAttendanceAlert(
      String tenantId,
      String recipientId,
      String studentId,
      long absenceCount,
      int threshold,
      String correlationId
  ) {
    if (!enabled) {
      return;
    }

    String normalizedTenantId = RequestContext.normalize(tenantId);
    String normalizedRecipientId = RequestContext.normalize(recipientId);
    String normalizedStudentId = RequestContext.normalize(studentId);
    String normalizedCorrelationId = RequestContext.normalize(correlationId);
    if (normalizedTenantId == null || normalizedRecipientId == null || normalizedStudentId == null) {
      return;
    }

    String title = "Attendance alert threshold reached";
    String body = "Student " + normalizedStudentId + " reached " + absenceCount
        + " absences in the last 30 days (threshold: " + threshold + ").";

    try {
      restClient.post()
          .uri("/internal/notifications")
          .headers(headers -> applyInternalAuthentication(headers, normalizedTenantId))
          .header(HeaderNames.CORRELATION_ID, normalizedCorrelationId == null ? "" : normalizedCorrelationId)
          .contentType(MediaType.APPLICATION_JSON)
          .body(new InternalNotificationRequest(
              normalizedTenantId,
              normalizedRecipientId,
              "ATTENDANCE_ALERT",
              title,
              body,
              "Student",
              normalizedStudentId
          ))
          .retrieve()
          .toBodilessEntity();
    } catch (Exception ex) {
      LOG.error(
          "Failed to create notification tenant={} recipient={} student={} correlation={}",
          normalizedTenantId,
          normalizedRecipientId,
          normalizedStudentId,
          normalizedCorrelationId,
          ex
      );
    }
  }

  private record InternalNotificationRequest(
      String tenantId,
      String recipientId,
      String type,
      String title,
      String body,
      String entityType,
      String entityId
  ) {
  }

  private void applyInternalAuthentication(HttpHeaders headers, String tenantId) {
    headers.setBearerAuth(tokenProvider.accessToken());
    headers.set(HeaderNames.TENANT_ID, tenantId);
  }
}
