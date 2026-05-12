package com.school.learning.client;

import com.school.core.constants.HeaderNames;
import com.school.web.RequestContext;
import com.school.web.InternalServiceTokenProvider;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class PeopleServiceClient {
  private static final Logger LOG = LoggerFactory.getLogger(PeopleServiceClient.class);

  private final RestClient restClient;
  private final InternalServiceTokenProvider tokenProvider;
  private final boolean enabled;

  public PeopleServiceClient(
      RestClient.Builder restClientBuilder,
      InternalServiceTokenProvider tokenProvider,
      @Value("${school.people.client.base-url:http://localhost:8083}") String baseUrl,
      @Value("${school.people.client.enabled:true}") boolean enabled
  ) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.tokenProvider = tokenProvider;
    this.enabled = enabled;
  }

  public List<String> listChildIds(String tenantId, String parentId, String correlationId) {
    if (!enabled) {
      return List.of();
    }

    String normalizedTenantId = RequestContext.normalize(tenantId);
    String normalizedParentId = RequestContext.normalize(parentId);
    String normalizedCorrelationId = RequestContext.normalize(correlationId);
    if (normalizedTenantId == null || normalizedParentId == null) {
      return List.of();
    }

    try {
      InternalParentChildrenResponse response = restClient.get()
          .uri("/internal/parents/{parentId}/children", normalizedParentId)
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.accessToken())
          .header(HeaderNames.TENANT_ID, normalizedTenantId)
          .header(HeaderNames.CORRELATION_ID, normalizedCorrelationId == null ? "" : normalizedCorrelationId)
          .accept(MediaType.APPLICATION_JSON)
          .retrieve()
          .body(InternalParentChildrenResponse.class);
      if (response == null || response.studentIds() == null) {
        return List.of();
      }
      return response.studentIds().stream()
          .map(RequestContext::normalize)
          .filter(Objects::nonNull)
          .toList();
    } catch (HttpClientErrorException.NotFound ex) {
      return List.of();
    } catch (Exception ex) {
      LOG.error(
          "Failed to resolve parent-child links tenant={} parent={} correlation={}",
          normalizedTenantId,
          normalizedParentId,
          normalizedCorrelationId,
          ex
      );
      return List.of();
    }
  }

  public boolean isLinked(String tenantId, String parentId, String studentId, String correlationId) {
    String normalizedStudentId = RequestContext.normalize(studentId);
    if (normalizedStudentId == null) {
      return false;
    }
    return listChildIds(tenantId, parentId, correlationId).contains(normalizedStudentId);
  }

  private record InternalParentChildrenResponse(String tenantId, String parentId, List<String> studentIds) {
  }
}
