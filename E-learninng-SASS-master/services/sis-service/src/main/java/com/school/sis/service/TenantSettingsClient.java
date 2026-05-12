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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class TenantSettingsClient {
  private static final Logger LOG = LoggerFactory.getLogger(TenantSettingsClient.class);

  private final RestClient restClient;
  private final InternalServiceTokenProvider tokenProvider;
  private final boolean enabled;

  public TenantSettingsClient(
      RestClient.Builder restClientBuilder,
      InternalServiceTokenProvider tokenProvider,
      @Value("${school.tenant.client.base-url:http://localhost:8081}") String baseUrl,
      @Value("${school.tenant.client.enabled:true}") boolean enabled
  ) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.tokenProvider = tokenProvider;
    this.enabled = enabled;
  }

  public String resolveSettingValue(String tenantId, String key, String correlationId) {
    if (!enabled) {
      return null;
    }

    String normalizedTenantId = RequestContext.normalize(tenantId);
    String normalizedKey = RequestContext.normalize(key);
    String normalizedCorrelationId = RequestContext.normalize(correlationId);
    if (normalizedTenantId == null || normalizedKey == null) {
      return null;
    }

    try {
      InternalTenantSettingResponse response = restClient.get()
          .uri("/internal/tenants/{tenantId}/settings/{key}", normalizedTenantId, normalizedKey)
          .headers(headers -> applyInternalAuthentication(headers, normalizedTenantId))
          .header(HeaderNames.CORRELATION_ID, normalizedCorrelationId == null ? "" : normalizedCorrelationId)
          .accept(MediaType.APPLICATION_JSON)
          .retrieve()
          .body(InternalTenantSettingResponse.class);
      return response == null ? null : RequestContext.normalize(response.value());
    } catch (HttpClientErrorException.NotFound ex) {
      return null;
    } catch (Exception ex) {
      LOG.error(
          "Failed to resolve tenant setting tenant={} key={} correlation={}",
          normalizedTenantId,
          normalizedKey,
          normalizedCorrelationId,
          ex
      );
      return null;
    }
  }

  private record InternalTenantSettingResponse(String tenantId, String key, String value) {
  }

  private void applyInternalAuthentication(HttpHeaders headers, String tenantId) {
    headers.setBearerAuth(tokenProvider.accessToken());
    headers.set(HeaderNames.TENANT_ID, tenantId);
  }
}
