package com.school.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.gateway.filter.TenantStatusGatewayFilter;
import com.school.gateway.tenant.TenantStatusCache;
import java.io.IOException;
import java.security.Principal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebExchangeDecorator;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

@ExtendWith(OutputCaptureExtension.class)
class TenantStatusFilterTests {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private MockWebServer tenantService;

  @AfterEach
  void tearDown() throws IOException {
    if (tenantService != null) {
      tenantService.shutdown();
    }
  }

  @Test
  void activeTenantPassesThrough() throws Exception {
    tenantService = new MockWebServer();
    tenantService.start();
    tenantService.enqueue(tokenResponse());
    tenantService.enqueue(jsonStatus("tenant_alpha", "ACTIVE"));

    TenantStatusGatewayFilter filter = newFilter(tenantService.url("/").toString());
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.filter(withAuthentication(baseExchange("tenant_alpha", "01ACTIVE"), schoolAdminAuthentication()), okChain(chainCalled))
        .block(Duration.ofSeconds(2));
    filter.filter(
            withAuthentication(baseExchange("tenant_alpha", "01ACTIVE"), schoolAdminAuthentication()),
            okChain(new AtomicBoolean())
        )
        .block(Duration.ofSeconds(2));

    assertThat(chainCalled.get()).isTrue();

    RecordedRequest tokenRequest = tenantService.takeRequest(1, TimeUnit.SECONDS);
    assertThat(tokenRequest).isNotNull();
    assertThat(tokenRequest.getPath()).isEqualTo("/oauth/token");
    assertThat(tokenRequest.getHeader("Content-Type")).contains("application/x-www-form-urlencoded");
    assertThat(tokenRequest.getBody().readUtf8()).contains("grant_type=client_credentials");

    RecordedRequest statusRequest = tenantService.takeRequest(1, TimeUnit.SECONDS);
    assertThat(statusRequest).isNotNull();
    assertThat(statusRequest.getPath()).isEqualTo("/internal/tenants/tenant_alpha/status");
    assertThat(statusRequest.getHeader("Authorization")).isEqualTo("Bearer gateway-service-token");
    assertThat(statusRequest.getHeader(HeaderNames.TENANT_ID)).isNull();
    assertThat(statusRequest.getHeader(HeaderNames.CORRELATION_ID)).isEqualTo("01ACTIVE");
    assertThat(tenantService.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
  }

  @Test
  void suspendedTenantReturns403() throws Exception {
    tenantService = new MockWebServer();
    tenantService.start();
    tenantService.enqueue(tokenResponse());
    tenantService.enqueue(jsonStatus("tenant_alpha", "SUSPENDED"));

    TenantStatusGatewayFilter filter = newFilter(tenantService.url("/").toString());
    AtomicBoolean chainCalled = new AtomicBoolean(false);
    MockServerWebExchange exchange = baseExchange("tenant_alpha", "01SUSPENDED");

    filter.filter(withAuthentication(exchange, schoolAdminAuthentication()), okChain(chainCalled)).block(Duration.ofSeconds(2));

    assertThat(chainCalled.get()).isFalse();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    JsonNode body = objectMapper.readTree(exchange.getResponse().getBodyAsString().block(Duration.ofSeconds(1)));
    assertThat(body.get("code").asText()).isEqualTo("FORBIDDEN");
    assertThat(body.get("message").asText()).isEqualTo("Tenant is SUSPENDED");
    assertThat(body.get("correlationId").asText()).isEqualTo("01SUSPENDED");
  }

  @Test
  void archivedTenantReturnsForbidden() throws Exception {
    tenantService = new MockWebServer();
    tenantService.start();
    tenantService.enqueue(tokenResponse());
    tenantService.enqueue(jsonStatus("tenant_alpha", "ARCHIVED"));

    TenantStatusGatewayFilter filter = newFilter(tenantService.url("/").toString());
    AtomicBoolean chainCalled = new AtomicBoolean(false);
    MockServerWebExchange exchange = baseExchange("tenant_alpha", "01ARCHIVED");

    filter.filter(withAuthentication(exchange, schoolAdminAuthentication()), okChain(chainCalled)).block(Duration.ofSeconds(2));

    assertThat(chainCalled.get()).isFalse();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    JsonNode body = objectMapper.readTree(exchange.getResponse().getBodyAsString().block(Duration.ofSeconds(1)));
    assertThat(body.get("message").asText()).contains("ARCHIVED");
  }

  @Test
  void superAdminBypassesSuspendedTenantCheck() throws Exception {
    tenantService = new MockWebServer();
    tenantService.start();

    TenantStatusGatewayFilter filter = newFilter(tenantService.url("/").toString());
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.filter(withAuthentication(baseExchange("tenant_alpha", "01SUPER"), superAdminAuthentication()), okChain(chainCalled))
        .block(Duration.ofSeconds(2));

    assertThat(chainCalled.get()).isTrue();
    assertThat(tenantService.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
  }

  @Test
  void tenantServiceDownReturnServiceUnavailable(CapturedOutput output) throws Exception {
    tenantService = new MockWebServer();
    tenantService.start();
    String baseUrl = tenantService.url("/").toString();
    tenantService.shutdown();
    tenantService = null;

    TenantStatusGatewayFilter filter = newFilter(baseUrl);
    AtomicBoolean chainCalled = new AtomicBoolean(false);
    MockServerWebExchange exchange = baseExchange("tenant_alpha", "01DOWN");

    filter.filter(withAuthentication(exchange, schoolAdminAuthentication()), okChain(chainCalled))
        .block(Duration.ofSeconds(2));

    assertThat(chainCalled.get()).isFalse();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    JsonNode body = objectMapper.readTree(exchange.getResponse().getBodyAsString().block(Duration.ofSeconds(1)));
    assertThat(body.get("code").asText()).isEqualTo("SERVICE_UNAVAILABLE");
    assertThat(body.get("message").asText()).isEqualTo("Tenant service unavailable");
    assertThat(body.get("correlationId").asText()).isEqualTo("01DOWN");
    assertThat(output.getOut()).contains("Tenant status lookup failed for tenantId=tenant_alpha, rejecting request");
  }

  @Test
  void missingInternalServiceSecretFailsFast() {
    WebClient.Builder builder = WebClient.builder();

    assertThatThrownBy(() -> new TenantStatusCache(
        builder,
        "http://localhost:8081",
        "gateway",
        "",
        "http://localhost:8080/realms/school-saas/protocol/openid-connect/token",
        null
    ))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("school.internal.service-auth.client-id, client-secret and issuer-uri/token-uri");
  }

  private TenantStatusGatewayFilter newFilter(String baseUrl) {
    HttpClient httpClient = HttpClient.create().responseTimeout(Duration.ofSeconds(1));
    WebClient.Builder builder = WebClient.builder()
        .clientConnector(new ReactorClientHttpConnector(httpClient));
    TenantStatusCache cache = new TenantStatusCache(
        builder,
        baseUrl,
        "gateway",
        "test-internal-client-secret",
        baseUrl + "oauth/token",
        null
    );
    return new TenantStatusGatewayFilter(cache, objectMapper);
  }

  private MockResponse tokenResponse() {
    return new MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody("""
            {
              "access_token": "gateway-service-token",
              "expires_in": 300
            }
            """);
  }

  private MockResponse jsonStatus(String tenantId, String status) {
    return new MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody("""
            {
              "tenantId": "%s",
              "status": "%s"
            }
            """.formatted(tenantId, status));
  }

  private GatewayFilterChain okChain(AtomicBoolean chainCalled) {
    return exchange -> {
      chainCalled.set(true);
      exchange.getResponse().setStatusCode(HttpStatus.OK);
      return exchange.getResponse().setComplete();
    };
  }

  private MockServerWebExchange baseExchange(String tenantId, String correlationId) {
    return MockServerWebExchange.from(
        MockServerHttpRequest.get("/api/tenant/v1/tenants")
            .header(HeaderNames.TENANT_ID, tenantId)
            .header(HeaderNames.CORRELATION_ID, correlationId)
            .build()
    );
  }

  private Authentication schoolAdminAuthentication() {
    return new TestingAuthenticationToken(
        "tenant-user",
        "n/a",
        List.of(new SimpleGrantedAuthority("ROLE_SCHOOL_ADMIN"))
    );
  }

  private Authentication superAdminAuthentication() {
    return new TestingAuthenticationToken(
        "super-admin",
        "n/a",
        List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
    );
  }

  private ServerWebExchange withAuthentication(ServerWebExchange exchange, Authentication authentication) {
    return new ServerWebExchangeDecorator(exchange) {
      @Override
      @SuppressWarnings("unchecked")
      public <T extends Principal> Mono<T> getPrincipal() {
        return Mono.just((T) authentication);
      }
    };
  }
}
