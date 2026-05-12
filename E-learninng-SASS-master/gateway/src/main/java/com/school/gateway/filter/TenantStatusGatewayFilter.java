package com.school.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.gateway.tenant.TenantLookupException;
import com.school.gateway.tenant.TenantStatusCache;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class TenantStatusGatewayFilter implements GlobalFilter, Ordered {
  private static final Logger LOG = LoggerFactory.getLogger(TenantStatusGatewayFilter.class);
  private static final String ACTIVE = "ACTIVE";
  private static final String SUSPENDED = "SUSPENDED";
  private static final String ARCHIVED = "ARCHIVED";

  private final TenantStatusCache tenantStatusCache;
  private final ObjectMapper objectMapper;

  public TenantStatusGatewayFilter(TenantStatusCache tenantStatusCache, ObjectMapper objectMapper) {
    this.tenantStatusCache = tenantStatusCache;
    this.objectMapper = objectMapper;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    String tenantId = normalize(exchange.getRequest().getHeaders().getFirst(HeaderNames.TENANT_ID));
    if (tenantId == null) {
      return chain.filter(exchange);
    }

    String correlationId = normalize(exchange.getRequest().getHeaders().getFirst(HeaderNames.CORRELATION_ID));
    return exchange.getPrincipal()
        .ofType(Authentication.class)
        .map(this::isSuperAdmin)
        .defaultIfEmpty(false)
        .flatMap(isSuperAdmin -> {
          if (isSuperAdmin) {
            return chain.filter(exchange);
          }

          return tenantStatusCache.getStatus(tenantId, correlationId)
              .flatMap(status -> {
                if (SUSPENDED.equals(status) || ARCHIVED.equals(status)) {
                  LOG.warn("Blocked request for tenant {} with status {}", tenantId, status);
                  return rejectWithStatus(
                      exchange,
                      HttpStatus.FORBIDDEN,
                      "Tenant is " + status,
                      correlationId
                  );
                }

                if (ACTIVE.equals(status)) {
                  return chain.filter(exchange);
                }

                LOG.warn("Rejecting request for tenant {} because tenant status {} is not allowed", tenantId, status);
                return rejectWithStatus(
                    exchange,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Tenant service unavailable",
                    correlationId
                );
              })
              .onErrorResume(TenantLookupException.class, ex ->
                  rejectWithStatus(
                      exchange,
                      HttpStatus.SERVICE_UNAVAILABLE,
                      "Tenant service unavailable",
                      correlationId
                  ));
        });
  }

  @Override
  public int getOrder() {
    // After correlation id and tenant header propagation, before downstream routing.
    return Ordered.HIGHEST_PRECEDENCE + 20;
  }

  private Mono<Void> rejectWithStatus(
      ServerWebExchange exchange,
      HttpStatus status,
      String message,
      String correlationId
  ) {
    ServerHttpResponse response = exchange.getResponse();
    response.setStatusCode(status);
    response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
    if (correlationId != null) {
      response.getHeaders().set(HeaderNames.CORRELATION_ID, correlationId);
    }

    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("code", status.name());
    payload.put("message", message);
    payload.put("correlationId", correlationId);

    try {
      DataBuffer buffer = response.bufferFactory()
          .wrap(objectMapper.writeValueAsBytes(payload));
      return response.writeWith(Mono.just(buffer));
    } catch (Exception ex) {
      String fallback = """
          {"code":"%s","message":"%s","correlationId":"%s"}
          """.formatted(status.name(), message, correlationId == null ? "" : correlationId).trim();
      DataBuffer buffer = response.bufferFactory().wrap(fallback.getBytes(StandardCharsets.UTF_8));
      return response.writeWith(Mono.just(buffer));
    }
  }

  private boolean isSuperAdmin(Authentication authentication) {
    return authentication.getAuthorities().stream()
        .map(authority -> authority.getAuthority())
        .filter(authority -> authority != null)
        .anyMatch(authority -> authority.contains("SUPER_ADMIN"));
  }

  private static String normalize(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
