package com.school.gateway;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.core.util.IdGenerator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class CorrelationIdGatewayFilter implements WebFilter, Ordered {
  private static final Logger LOG = LoggerFactory.getLogger(CorrelationIdGatewayFilter.class);

  private final ObjectMapper objectMapper;

  public CorrelationIdGatewayFilter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String correlationId = GatewayRequestContext.normalize(
        exchange.getRequest().getHeaders().getFirst(HeaderNames.CORRELATION_ID)
    );
    if (correlationId == null) {
      correlationId = IdGenerator.ulid();
    }

    String finalCorrelationId = correlationId;
    long startNanos = System.nanoTime();
    ServerHttpRequest request = exchange.getRequest().mutate()
        .headers(headers -> headers.set(HeaderNames.CORRELATION_ID, finalCorrelationId))
        .build();
    ServerWebExchange mutated = exchange.mutate().request(request).build();
    mutated.getAttributes().put(GatewayRequestContext.ATTRIBUTE_CORRELATION_ID, finalCorrelationId);
    mutated.getResponse().getHeaders().set(HeaderNames.CORRELATION_ID, finalCorrelationId);

    return chain.filter(mutated)
        .contextWrite(context -> context.put(GatewayRequestContext.MDC_CORRELATION_ID, finalCorrelationId))
        .doFinally(signalType -> logRequest(mutated, finalCorrelationId, startNanos));
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  private void logRequest(ServerWebExchange exchange, String correlationId, long startNanos) {
    long durationMillis = (System.nanoTime() - startNanos) / 1_000_000;
    HttpStatusCode statusCode = exchange.getResponse().getStatusCode();
    int status = statusCode != null ? statusCode.value() : 200;
    String tenantId = GatewayRequestContext.normalize(exchange.getAttribute(GatewayRequestContext.ATTRIBUTE_TENANT_ID));

    try {
      MDC.put(GatewayRequestContext.MDC_CORRELATION_ID, correlationId);
      if (tenantId != null) {
        MDC.put(GatewayRequestContext.MDC_TENANT_ID, tenantId);
      }
      LOG.info(toJsonLog(exchange, status, durationMillis));
    } finally {
      MDC.remove(GatewayRequestContext.MDC_CORRELATION_ID);
      MDC.remove(GatewayRequestContext.MDC_TENANT_ID);
    }
  }

  private String toJsonLog(ServerWebExchange exchange, int status, long durationMillis) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("event", "gateway_request");
    payload.put("method", exchange.getRequest().getMethod().name());
    payload.put("path", exchange.getRequest().getURI().getPath());
    payload.put("status", status);
    payload.put("durationMs", durationMillis);

    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException ex) {
      return "{\"event\":\"gateway_request\",\"status\":" + status + ",\"durationMs\":" + durationMillis + "}";
    }
  }
}
