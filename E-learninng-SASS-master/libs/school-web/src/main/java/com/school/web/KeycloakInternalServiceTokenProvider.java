package com.school.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

public class KeycloakInternalServiceTokenProvider implements InternalServiceTokenProvider {
  private static final Duration REFRESH_SKEW = Duration.ofSeconds(20);

  private final RestClient restClient;
  private final InternalServiceAuthProperties properties;
  private final String fallbackIssuerUri;

  private volatile CachedToken cachedToken;

  public KeycloakInternalServiceTokenProvider(
      RestClient restClient,
      InternalServiceAuthProperties properties,
      String fallbackIssuerUri
  ) {
    this.restClient = restClient;
    this.properties = properties;
    this.fallbackIssuerUri = normalize(fallbackIssuerUri);
  }

  @Override
  public boolean isConfigured() {
    if (!properties.isEnabled()) {
      return false;
    }
    return normalize(properties.getClientId()) != null
        && normalize(properties.getClientSecret()) != null
        && resolveTokenUri() != null;
  }

  @Override
  public String accessToken() {
    if (!properties.isEnabled()) {
      throw new IllegalStateException("Internal service authentication is disabled");
    }

    CachedToken current = cachedToken;
    Instant now = Instant.now();
    if (current != null && current.expiresAt().isAfter(now.plus(REFRESH_SKEW))) {
      return current.token();
    }

    synchronized (this) {
      current = cachedToken;
      now = Instant.now();
      if (current != null && current.expiresAt().isAfter(now.plus(REFRESH_SKEW))) {
        return current.token();
      }
      CachedToken refreshedToken = requestAccessToken();
      cachedToken = refreshedToken;
      return refreshedToken.token();
    }
  }

  private CachedToken requestAccessToken() {
    String tokenUri = resolveTokenUri();
    String clientId = normalize(properties.getClientId());
    String clientSecret = normalize(properties.getClientSecret());
    if (tokenUri == null || clientId == null || clientSecret == null) {
      throw new IllegalStateException(
          "school.internal.service-auth.client-id, client-secret and issuer-uri/token-uri are required"
      );
    }

    MultiValueMap<String, String> payload = new LinkedMultiValueMap<>();
    payload.add("grant_type", "client_credentials");
    payload.add("client_id", clientId);
    payload.add("client_secret", clientSecret);
    String scope = normalize(properties.getScope());
    if (scope != null) {
      payload.add("scope", scope);
    }

    TokenResponse response = restClient.post()
        .uri(tokenUri)
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .accept(MediaType.APPLICATION_JSON)
        .body(payload)
        .retrieve()
        .body(TokenResponse.class);

    String accessToken = normalize(response == null ? null : response.accessToken());
    if (accessToken == null) {
      throw new IllegalStateException("Token endpoint returned an empty access_token");
    }

    long expiresInSeconds = response == null || response.expiresIn() == null
        ? 300L
        : Math.max(30L, response.expiresIn());
    return new CachedToken(accessToken, Instant.now().plusSeconds(expiresInSeconds));
  }

  private String resolveTokenUri() {
    String explicitTokenUri = normalize(properties.getTokenUri());
    if (explicitTokenUri != null) {
      return explicitTokenUri;
    }

    String issuerUri = normalize(properties.getIssuerUri());
    if (issuerUri == null) {
      issuerUri = fallbackIssuerUri;
    }
    if (issuerUri == null) {
      return null;
    }

    return issuerUri.endsWith("/")
        ? issuerUri + "protocol/openid-connect/token"
        : issuerUri + "/protocol/openid-connect/token";
  }

  private static String normalize(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private record CachedToken(String token, Instant expiresAt) {
  }

  private record TokenResponse(
      @JsonProperty("access_token") String accessToken,
      @JsonProperty("expires_in") Long expiresIn
  ) {
  }
}
