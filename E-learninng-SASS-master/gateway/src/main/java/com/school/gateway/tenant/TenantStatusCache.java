package com.school.gateway.tenant;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.school.core.constants.HeaderNames;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class TenantStatusCache {
  private static final Logger LOG = LoggerFactory.getLogger(TenantStatusCache.class);
  private static final Duration TTL = Duration.ofSeconds(30);
  private static final Duration TOKEN_REFRESH_SKEW = Duration.ofSeconds(20);
  private static final int MAX_SIZE = 10_000;
  private static final Set<String> KNOWN_STATUSES = Set.of("ACTIVE", "SUSPENDED", "ARCHIVED");

  private final Cache<String, String> cache = Caffeine.newBuilder()
      .expireAfterWrite(TTL)
      .maximumSize(MAX_SIZE)
      .build();

  private final WebClient tenantClient;
  private final WebClient tokenClient;
  private final String tokenUri;
  private final String clientId;
  private final String clientSecret;

  private final Object tokenLock = new Object();
  private volatile CachedToken cachedToken;

  public TenantStatusCache(
      WebClient.Builder webClientBuilder,
      @Value("${school.tenant.client.base-url:http://localhost:8081}") String baseUrl,
      @Value("${school.internal.service-auth.client-id:}") String clientId,
      @Value("${school.internal.service-auth.client-secret:}") String clientSecret,
      @Value("${school.internal.service-auth.token-uri:}") String tokenUri,
      @Value("${school.internal.service-auth.issuer-uri:${spring.security.oauth2.resourceserver.jwt.issuer-uri:}}")
      String issuerUri
  ) {
    this.tenantClient = webClientBuilder.baseUrl(baseUrl).build();
    this.tokenClient = webClientBuilder.build();
    this.clientId = normalize(clientId);
    this.clientSecret = normalize(clientSecret);
    String normalizedTokenUri = normalize(tokenUri);
    if (normalizedTokenUri == null) {
      String normalizedIssuerUri = normalize(issuerUri);
      if (normalizedIssuerUri != null) {
        normalizedTokenUri = normalizedIssuerUri.endsWith("/")
            ? normalizedIssuerUri + "protocol/openid-connect/token"
            : normalizedIssuerUri + "/protocol/openid-connect/token";
      }
    }
    this.tokenUri = normalizedTokenUri;
    requireInternalServiceAuth(this.clientId, this.clientSecret, this.tokenUri);
  }

  public Mono<String> getStatus(String tenantId) {
    return getStatus(tenantId, null);
  }

  public Mono<String> getStatus(String tenantId, String correlationId) {
    String normalizedTenantId = normalize(tenantId);
    if (normalizedTenantId == null) {
      return Mono.error(new TenantLookupException("Tenant id is required for status lookup"));
    }

    String cached = cache.getIfPresent(normalizedTenantId);
    if (cached != null) {
      return Mono.just(cached);
    }

    return accessToken()
        .flatMap(token -> tenantClient.get()
            .uri("/internal/tenants/{id}/status", normalizedTenantId)
            .headers(headers -> {
              headers.setBearerAuth(token);
              String normalizedCorrelationId = normalize(correlationId);
              if (normalizedCorrelationId != null) {
                headers.set(HeaderNames.CORRELATION_ID, normalizedCorrelationId);
              }
            })
            .retrieve()
            .bodyToMono(TenantStatusResponse.class))
        .switchIfEmpty(Mono.error(new TenantLookupException("Tenant status lookup returned an empty response")))
        .map(response -> normalizeStatus(response.status()))
        .doOnNext(status -> cache.put(normalizedTenantId, status))
        .onErrorResume(ex -> {
          if (ex instanceof TenantLookupException) {
            return Mono.error(ex);
          }
          LOG.error("Tenant status lookup failed for tenantId={}, rejecting request", normalizedTenantId, ex);
          return Mono.error(new TenantLookupException("Tenant status unavailable"));
        });
  }

  public void invalidate(String tenantId) {
    String normalizedTenantId = normalize(tenantId);
    if (normalizedTenantId != null) {
      cache.invalidate(normalizedTenantId);
    }
  }

  private static String normalize(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static String normalizeStatus(String status) {
    String normalized = normalize(status);
    if (normalized == null) {
      throw new TenantLookupException("Tenant status is missing from tenant-service response");
    }

    String upperCaseStatus = normalized.toUpperCase(Locale.ROOT);
    if (!KNOWN_STATUSES.contains(upperCaseStatus)) {
      throw new TenantLookupException("Unexpected tenant status returned by tenant-service: " + upperCaseStatus);
    }
    return upperCaseStatus;
  }

  private static void requireInternalServiceAuth(String clientId, String clientSecret, String tokenUri) {
    if (!StringUtils.hasText(clientId) || !StringUtils.hasText(clientSecret) || !StringUtils.hasText(tokenUri)) {
      throw new IllegalStateException(
          "school.internal.service-auth.client-id, client-secret and issuer-uri/token-uri are required"
      );
    }
  }

  private Mono<String> accessToken() {
    return Mono.fromCallable(this::resolveAccessToken)
        .subscribeOn(Schedulers.boundedElastic());
  }

  private String resolveAccessToken() {
    if (tokenUri == null || clientId == null || clientSecret == null) {
      throw new TenantLookupException(
          "Internal service authentication is not configured (school.internal.service-auth.*)"
      );
    }

    CachedToken current = cachedToken;
    Instant now = Instant.now();
    if (current != null && current.expiresAt().isAfter(now.plus(TOKEN_REFRESH_SKEW))) {
      return current.token();
    }

    synchronized (tokenLock) {
      current = cachedToken;
      now = Instant.now();
      if (current != null && current.expiresAt().isAfter(now.plus(TOKEN_REFRESH_SKEW))) {
        return current.token();
      }

      TokenResponse response = tokenClient.post()
          .uri(tokenUri)
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(BodyInserters.fromFormData("grant_type", "client_credentials")
              .with("client_id", clientId)
              .with("client_secret", clientSecret))
          .retrieve()
          .bodyToMono(TokenResponse.class)
          .block(Duration.ofSeconds(5));

      String token = normalize(response == null ? null : response.accessToken());
      if (token == null) {
        throw new TenantLookupException("Token endpoint returned an empty access_token");
      }

      long expiresInSeconds = response == null || response.expiresIn() == null
          ? 300L
          : Math.max(30L, response.expiresIn());
      CachedToken refreshed = new CachedToken(token, now.plusSeconds(expiresInSeconds));
      cachedToken = refreshed;
      return refreshed.token();
    }
  }

  private record TenantStatusResponse(String tenantId, String status) {
  }

  private record TokenResponse(
      @JsonProperty("access_token") String accessToken,
      @JsonProperty("expires_in") Long expiresIn
  ) {
  }

  private record CachedToken(String token, Instant expiresAt) {
  }
}
