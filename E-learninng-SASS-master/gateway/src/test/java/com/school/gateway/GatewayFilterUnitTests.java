package com.school.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebExchangeDecorator;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

class GatewayFilterUnitTests {

  @Test
  void tenantHeaderFilterPropagatesTenantHeaderFromJwt() {
    TenantHeaderGatewayFilter filter = new TenantHeaderGatewayFilter();
    MockServerWebExchange exchange = MockServerWebExchange.from(
        MockServerHttpRequest.get("/api/tenant/v1/tenants").build()
    );
    AtomicReference<ServerWebExchange> seenExchange = new AtomicReference<>();

    GatewayFilterChain chain = ex -> {
      seenExchange.set(ex);
      return Mono.empty();
    };

    filter.filter(withPrincipal(exchange, jwt("tenant_alpha", "SCHOOL_ADMIN")), chain)
        .block(Duration.ofSeconds(1));

    assertThat(seenExchange.get()).isNotNull();
    assertThat(seenExchange.get().getRequest().getHeaders().getFirst(HeaderNames.TENANT_ID)).isEqualTo("tenant_alpha");
  }

  @Test
  void tenantHeaderFilterRejectsMissingTenantForNonSuperAdmin() {
    TenantHeaderGatewayFilter filter = new TenantHeaderGatewayFilter();
    MockServerWebExchange exchange = MockServerWebExchange.from(
        MockServerHttpRequest.get("/api/tenant/v1/tenants").build()
    );
    AtomicBoolean chainCalled = new AtomicBoolean(false);

    filter.filter(withPrincipal(exchange, jwtWithoutTenant("SCHOOL_ADMIN")), ex -> {
      chainCalled.set(true);
      return Mono.empty();
    })
        .block(Duration.ofSeconds(1));

    assertThat(chainCalled.get()).isFalse();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(exchange.getResponse().getHeaders().getFirst(HeaderNames.CORRELATION_ID)).isNull();
  }

  @Test
  void tenantHeaderFilterAllowsSuperAdminWithoutTenantClaim() {
    TenantHeaderGatewayFilter filter = new TenantHeaderGatewayFilter();
    MockServerWebExchange exchange = MockServerWebExchange.from(
        MockServerHttpRequest.post("/api/tenant/v1/tenants").build()
    );
    AtomicReference<ServerWebExchange> seenExchange = new AtomicReference<>();

    GatewayFilterChain chain = ex -> {
      seenExchange.set(ex);
      return Mono.empty();
    };

    filter.filter(withPrincipal(exchange, jwtWithoutTenant("SUPER_ADMIN")), chain)
        .block(Duration.ofSeconds(1));

    assertThat(seenExchange.get()).isNotNull();
    assertThat(seenExchange.get().getRequest().getHeaders().getFirst(HeaderNames.TENANT_ID)).isNull();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
  }

  @Test
  void correlationFilterAddsCorrelationIdToRequestAndResponse() {
    CorrelationIdGatewayFilter filter = new CorrelationIdGatewayFilter(new ObjectMapper());
    MockServerWebExchange exchange = MockServerWebExchange.from(
        MockServerHttpRequest.get("/api/tenant/v1/tenants").build()
    );
    AtomicReference<ServerWebExchange> seenExchange = new AtomicReference<>();

    WebFilterChain chain = ex -> {
      seenExchange.set(ex);
      ex.getResponse().setStatusCode(HttpStatus.NO_CONTENT);
      return ex.getResponse().setComplete();
    };

    filter.filter(exchange, chain).block(Duration.ofSeconds(1));

    assertThat(seenExchange.get()).isNotNull();
    String correlationId = seenExchange.get().getRequest().getHeaders().getFirst(HeaderNames.CORRELATION_ID);
    assertThat(correlationId).isNotBlank();
    assertThat(exchange.getResponse().getHeaders().getFirst(HeaderNames.CORRELATION_ID)).isEqualTo(correlationId);
  }

  private static Authentication authentication(Jwt jwt) {
    return new JwtAuthenticationToken(jwt);
  }

  private static ServerWebExchange withPrincipal(ServerWebExchange exchange, Jwt jwt) {
    Authentication authentication = authentication(jwt);
    return new ServerWebExchangeDecorator(exchange) {
      @Override
      @SuppressWarnings("unchecked")
      public <T extends Principal> Mono<T> getPrincipal() {
        return Mono.just((T) authentication);
      }
    };
  }

  private static Jwt jwt(String tenantId, String role) {
    return Jwt.withTokenValue("token")
        .header("alg", "none")
        .claim(JwtClaimNames.SUBJECT, "test-user")
        .claim(JwtClaimNames.TENANT_ID, tenantId)
        .claim("realm_access", Map.of("roles", List.of(role)))
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(300))
        .build();
  }

  private static Jwt jwtWithoutTenant(String role) {
    return Jwt.withTokenValue("token")
        .header("alg", "none")
        .claim(JwtClaimNames.SUBJECT, "test-user")
        .claim("realm_access", Map.of("roles", List.of(role)))
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(300))
        .build();
  }
}
