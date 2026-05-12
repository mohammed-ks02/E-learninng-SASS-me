package com.school.gateway;

import com.school.core.constants.HeaderNames;
import org.springframework.web.server.ServerWebExchange;

final class GatewayRequestContext {
  static final String ATTRIBUTE_CORRELATION_ID = GatewayRequestContext.class.getName() + ".correlationId";
  static final String ATTRIBUTE_TENANT_ID = GatewayRequestContext.class.getName() + ".tenantId";

  static final String MDC_CORRELATION_ID = "correlationId";
  static final String MDC_TENANT_ID = "tenantId";

  private GatewayRequestContext() {}

  static String normalize(String value) {
    if (value == null) {
      return null;
    }

    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  static String resolveCorrelationId(ServerWebExchange exchange) {
    String fromAttribute = normalize(exchange.getAttribute(ATTRIBUTE_CORRELATION_ID));
    if (fromAttribute != null) {
      return fromAttribute;
    }

    return normalize(exchange.getRequest().getHeaders().getFirst(HeaderNames.CORRELATION_ID));
  }
}
