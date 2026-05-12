package com.school.comm.service;

import com.school.core.constants.HeaderNames;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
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
public class PeopleDirectoryClient {
  private static final Logger LOG = LoggerFactory.getLogger(PeopleDirectoryClient.class);

  private final RestClient restClient;
  private final boolean enabled;
  private final InternalServiceTokenProvider tokenProvider;

  public PeopleDirectoryClient(
      RestClient.Builder restClientBuilder,
      InternalServiceTokenProvider tokenProvider,
      @Value("${school.people.client.base-url:http://localhost:8083}") String baseUrl,
      @Value("${school.people.client.enabled:true}") boolean enabled
  ) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.tokenProvider = tokenProvider;
    this.enabled = enabled;
  }

  public boolean hasActorRole(String tenantId, String actorId, String expectedRole, String correlationId) {
    if (!enabled) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "People service is unavailable");
    }

    String normalizedTenantId = RequestContext.normalize(tenantId);
    String normalizedActorId = RequestContext.normalize(actorId);
    String normalizedExpectedRole = RequestContext.normalize(expectedRole);
    String normalizedCorrelationId = RequestContext.normalize(correlationId);
    if (normalizedTenantId == null || normalizedActorId == null || normalizedExpectedRole == null) {
      return false;
    }

    try {
      InternalActorProfileResponse response = restClient.get()
          .uri("/internal/actors/{actorId}", normalizedActorId)
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.accessToken())
          .header(HeaderNames.TENANT_ID, normalizedTenantId)
          .header(HeaderNames.CORRELATION_ID, normalizedCorrelationId == null ? "" : normalizedCorrelationId)
          .accept(MediaType.APPLICATION_JSON)
          .retrieve()
          .body(InternalActorProfileResponse.class);
      return response != null && normalizedExpectedRole.equals(RequestContext.normalize(response.role()));
    } catch (HttpClientErrorException.NotFound ex) {
      return false;
    } catch (Exception ex) {
      LOG.error(
          "Failed to resolve actor tenant={} actor={} expectedRole={} correlation={}",
          normalizedTenantId,
          normalizedActorId,
          normalizedExpectedRole,
          normalizedCorrelationId,
          ex
      );
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "People service is unavailable", ex);
    }
  }

  private record InternalActorProfileResponse(String tenantId, String actorId, String profileId, String role) {
  }
}
