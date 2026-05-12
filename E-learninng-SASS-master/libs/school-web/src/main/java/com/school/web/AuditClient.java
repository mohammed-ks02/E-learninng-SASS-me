package com.school.web;

import com.school.core.constants.HeaderNames;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

public class AuditClient {
  private static final Logger LOG = LoggerFactory.getLogger(AuditClient.class);

  private final RestClient restClient;
  private final AuditClientProperties properties;
  private final String defaultServiceName;
  private final InternalServiceTokenProvider tokenProvider;

  public AuditClient(
      RestClient restClient,
      AuditClientProperties properties,
      String defaultServiceName,
      InternalServiceTokenProvider tokenProvider
  ) {
    this.restClient = restClient;
    this.properties = properties;
    this.defaultServiceName = RequestContext.normalize(defaultServiceName);
    this.tokenProvider = tokenProvider;
    if (properties.isEnabled() && (tokenProvider == null || !tokenProvider.isConfigured())) {
      throw new IllegalStateException(
          "school.internal.service-auth.client-id, client-secret and issuer-uri/token-uri are required when "
              + "school.audit.client.enabled=true"
      );
    }
  }

  public void record(AuditEntry entry) {
    if (!properties.isEnabled() || entry == null) {
      return;
    }

    AuditEntry payload = new AuditEntry(
        RequestContext.normalize(entry.tenantId()),
        RequestContext.normalize(entry.actorId()),
        RequestContext.normalize(entry.actorRole()),
        RequestContext.normalize(entry.action()),
        RequestContext.normalize(entry.entityType()),
        RequestContext.normalize(entry.entityId()),
        entry.beforeState(),
        entry.afterState(),
        RequestContext.normalize(entry.correlationId()),
        RequestContext.normalize(entry.serviceName()) == null ? defaultServiceName : RequestContext.normalize(entry.serviceName())
    );

    try {
      restClient.post()
          .uri("/internal/audit-logs")
          .headers(headers -> headers.addAll(buildInternalHeaders()))
          .body(payload)
          .retrieve()
          .toBodilessEntity();
    } catch (Exception ex) {
      LOG.error(
          "Failed to record audit action={} entityType={} correlation={}",
          payload.action(),
          payload.entityType(),
          payload.correlationId(),
          ex
      );
    }
  }

  private HttpHeaders buildInternalHeaders() {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.setBearerAuth(tokenProvider.accessToken());

    String correlationId = RequestContext.normalize(MDC.get(RequestContext.MDC_CORRELATION_ID));
    if (correlationId != null) {
      headers.set(HeaderNames.CORRELATION_ID, correlationId);
    }

    return headers;
  }
}
