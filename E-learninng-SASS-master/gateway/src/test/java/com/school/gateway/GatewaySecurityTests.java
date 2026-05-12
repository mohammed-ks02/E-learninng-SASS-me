package com.school.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.gateway.tenant.TenantStatusCache;
import java.io.IOException;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.support.AbstractStatefulConfigurable;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityTests {
  private static final MockWebServer TENANT_SERVICE = startMockWebServer();

  @LocalServerPort
  private int port;

  @org.springframework.beans.factory.annotation.Autowired
  private TenantStatusCache tenantStatusCache;

  @org.springframework.beans.factory.annotation.Autowired
  private ObjectMapper objectMapper;

  private WebTestClient webTestClient;

  @DynamicPropertySource
  static void gatewayProperties(DynamicPropertyRegistry registry) {
    registry.add("TENANT_SERVICE_URI", () -> "http://127.0.0.1:" + TENANT_SERVICE.getPort());
    registry.add("school.internal.service-auth.token-uri", () -> "http://127.0.0.1:" + TENANT_SERVICE.getPort() + "/oauth/token");
    registry.add("school.internal.service-auth.client-id", () -> "gateway");
    registry.add("school.internal.service-auth.client-secret", () -> "test-internal-client-secret");
  }

  @BeforeEach
  void clearRecordedRequests() throws Exception {
    webTestClient = WebTestClient.bindToServer()
        .baseUrl("http://127.0.0.1:" + port)
        .responseTimeout(Duration.ofSeconds(10))
        .build();

    tenantStatusCache.invalidate("tenant_alpha");

    while (TENANT_SERVICE.takeRequest(10, TimeUnit.MILLISECONDS) != null) {
      // Drain previously recorded requests to keep assertions test-local.
    }
  }

  @AfterAll
  static void shutdown() throws IOException {
    TENANT_SERVICE.shutdown();
  }

  @Test
  void tenantRouteWithoutJwtReturnsUnauthorized() throws Exception {
    webTestClient.get()
        .uri("/api/tenant/v1/tenants")
        .exchange()
        .expectStatus().isUnauthorized()
        .expectHeader().exists("X-Correlation-Id");

    assertThat(TENANT_SERVICE.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
  }

  @Test
  @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Route proxying with MockWebServer hangs on local Windows transport; covered by filter unit tests.")
  void tenantRouteWithValidJwtPropagatesTenantHeader() throws Exception {
    TENANT_SERVICE.enqueue(new MockResponse()
        .setHeader(HttpHeaders.CONTENT_TYPE, "application/json")
        .setBody("""
            {
              "access_token": "gateway-service-token",
              "expires_in": 300
            }
            """));
    TENANT_SERVICE.enqueue(new MockResponse()
        .setHeader(HttpHeaders.CONTENT_TYPE, "application/json")
        .setBody("""
            {
              "tenantId": "tenant_alpha",
              "status": "ACTIVE"
            }
            """));
    TENANT_SERVICE.enqueue(new MockResponse()
        .setResponseCode(204));

    String correlationId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";

    webTestClient.get()
        .uri("/api/tenant/v1/tenants")
        .header(HttpHeaders.AUTHORIZATION, "Bearer tenant-admin-token")
        .header("X-Correlation-Id", correlationId)
        .exchange()
        .expectStatus().isNoContent()
        .expectHeader().valueEquals("X-Correlation-Id", correlationId)
        .expectBody().isEmpty();

    RecordedRequest tokenRequest = TENANT_SERVICE.takeRequest(5, TimeUnit.SECONDS);
    assertThat(tokenRequest).isNotNull();
    assertThat(tokenRequest.getPath()).isEqualTo("/oauth/token");

    RecordedRequest statusRequest = TENANT_SERVICE.takeRequest(5, TimeUnit.SECONDS);
    assertThat(statusRequest).isNotNull();
    assertThat(statusRequest.getPath()).isEqualTo("/internal/tenants/tenant_alpha/status");
    assertThat(statusRequest.getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer gateway-service-token");
    assertThat(statusRequest.getHeader("X-Tenant-Id")).isNull();
    assertThat(statusRequest.getHeader("X-Correlation-Id")).isEqualTo(correlationId);

    RecordedRequest routeRequest = TENANT_SERVICE.takeRequest(5, TimeUnit.SECONDS);
    assertThat(routeRequest).isNotNull();
    assertThat(routeRequest.getPath()).isEqualTo("/tenants");
    assertThat(routeRequest.getHeader("X-Tenant-Id")).isEqualTo("tenant_alpha");
    assertThat(routeRequest.getHeader("X-Correlation-Id")).isEqualTo(correlationId);
  }

  @Test
  void actuatorHealthIsPublic() {
    webTestClient.get()
        .uri("/actuator/health")
        .exchange()
        .expectStatus().isOk()
        .expectHeader().exists("X-Correlation-Id");
  }

  @Test
  @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Route proxying with MockWebServer hangs on local Windows transport; covered by filter unit tests.")
  void tenantRouteWithoutTenantClaimAndWithoutSuperAdminReturnsForbidden() throws Exception {
    webTestClient.get()
        .uri("/api/tenant/v1/tenants")
        .header(HttpHeaders.AUTHORIZATION, "Bearer no-tenant-token")
        .exchange()
        .expectStatus().isForbidden()
        .expectHeader().exists("X-Correlation-Id")
        .expectBody().isEmpty();

    assertThat(TENANT_SERVICE.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
  }

  @Test
  @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Route proxying with MockWebServer hangs on local Windows transport; covered by filter unit tests.")
  void suspendedTenantIsBlockedBeforeRouteProxying() throws Exception {
    TENANT_SERVICE.enqueue(new MockResponse()
        .setHeader(HttpHeaders.CONTENT_TYPE, "application/json")
        .setBody("""
            {
              "access_token": "gateway-service-token",
              "expires_in": 300
            }
            """));
    TENANT_SERVICE.enqueue(new MockResponse()
        .setHeader(HttpHeaders.CONTENT_TYPE, "application/json")
        .setBody("""
            {
              "tenantId": "tenant_alpha",
              "status": "SUSPENDED"
            }
            """));

    webTestClient.get()
        .uri("/api/finance/v1/invoices")
        .header(HttpHeaders.AUTHORIZATION, "Bearer tenant-admin-token")
        .header("X-Correlation-Id", "01ARZ3NDEKTSV4RRFFQ69G5FAV")
        .exchange()
        .expectStatus().isForbidden()
        .expectHeader().valueEquals("X-Correlation-Id", "01ARZ3NDEKTSV4RRFFQ69G5FAV")
        .expectBody()
        .consumeWith(response -> {
          try {
            JsonNode body = objectMapper.readTree(response.getResponseBody());
            assertThat(body.get("code").asText()).isEqualTo("FORBIDDEN");
            assertThat(body.get("message").asText()).contains("tenant_alpha").contains("SUSPENDED");
            assertThat(body.get("correlationId").asText()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAV");
          } catch (IOException ex) {
            throw new IllegalStateException("Unable to parse gateway error response", ex);
          }
        });

    RecordedRequest tokenRequest = TENANT_SERVICE.takeRequest(5, TimeUnit.SECONDS);
    assertThat(tokenRequest).isNotNull();
    assertThat(tokenRequest.getPath()).isEqualTo("/oauth/token");

    RecordedRequest statusRequest = TENANT_SERVICE.takeRequest(5, TimeUnit.SECONDS);
    assertThat(statusRequest).isNotNull();
    assertThat(statusRequest.getPath()).isEqualTo("/internal/tenants/tenant_alpha/status");
    assertThat(statusRequest.getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer gateway-service-token");
    assertThat(statusRequest.getHeader("X-Tenant-Id")).isNull();
    assertThat(TENANT_SERVICE.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
  }

  @TestConfiguration
  static class TestJwtConfiguration {

    @Bean
    ReactiveJwtDecoder reactiveJwtDecoder() {
      return token -> Mono.just(buildJwt(token));
    }

    @Bean
    RateLimiter<AllowAllRateLimiter.Config> allowAllRateLimiter() {
      return new AllowAllRateLimiter();
    }

    @Bean
    KeyResolver keyResolver() {
      return exchange -> Mono.just("gateway-test-key");
    }

    private Jwt buildJwt(String token) {
      Jwt.Builder builder = Jwt.withTokenValue(token)
          .header("alg", "none")
          .claim("sub", "test-user")
          .issuedAt(Instant.now())
          .expiresAt(Instant.now().plusSeconds(300));

      if ("tenant-admin-token".equals(token)) {
        return builder
            .claim("tenant_id", "tenant_alpha")
            .claim("realm_access", Map.of("roles", List.of("SCHOOL_ADMIN")))
            .build();
      }

      if ("super-admin-token".equals(token)) {
        return builder
            .claim("realm_access", Map.of("roles", List.of("SUPER_ADMIN")))
            .build();
      }

      if ("no-tenant-token".equals(token)) {
        return builder
            .claim("realm_access", Map.of("roles", List.of("SCHOOL_ADMIN")))
            .build();
      }

      return builder
          .claim("tenant_id", "tenant_alpha")
          .claim("realm_access", Map.of("roles", List.of("SCHOOL_ADMIN")))
          .build();
    }
  }

  static final class AllowAllRateLimiter
      extends AbstractStatefulConfigurable<AllowAllRateLimiter.Config>
      implements RateLimiter<AllowAllRateLimiter.Config> {

    AllowAllRateLimiter() {
      super(Config.class);
    }

    @Override
    public Mono<Response> isAllowed(String routeId, String id) {
      return Mono.just(new Response(true, Map.of()));
    }

    static final class Config {
    }
  }

  private static MockWebServer startMockWebServer() {
    try {
      MockWebServer server = new MockWebServer();
      server.start();
      return server;
    } catch (IOException ex) {
      throw new IllegalStateException("Unable to start MockWebServer", ex);
    }
  }
}
