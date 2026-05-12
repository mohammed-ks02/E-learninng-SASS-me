package com.school.web;

import com.school.core.constants.HeaderNames;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

public final class RequestContext {
  public static final String ATTRIBUTE_TENANT_ID = RequestContext.class.getName() + ".tenantId";
  public static final String ATTRIBUTE_CORRELATION_ID = RequestContext.class.getName() + ".correlationId";
  public static final String ATTRIBUTE_ACTOR_ID = RequestContext.class.getName() + ".actorId";

  public static final String MDC_TENANT_ID = "tenantId";
  public static final String MDC_CORRELATION_ID = "correlationId";
  public static final String MDC_ACTOR_ID = "actorId";

  private RequestContext() {}

  public static void setCorrelationId(
      HttpServletRequest request,
      HttpServletResponse response,
      String correlationId
  ) {
    String normalized = normalize(correlationId);
    if (normalized == null) {
      return;
    }

    request.setAttribute(ATTRIBUTE_CORRELATION_ID, normalized);
    response.setHeader(HeaderNames.CORRELATION_ID, normalized);
    MDC.put(MDC_CORRELATION_ID, normalized);
  }

  public static void setTenantId(HttpServletRequest request, String tenantId) {
    String normalized = normalize(tenantId);
    if (normalized == null) {
      return;
    }

    request.setAttribute(ATTRIBUTE_TENANT_ID, normalized);
    MDC.put(MDC_TENANT_ID, normalized);
  }

  public static void setActorId(HttpServletRequest request, String actorId) {
    String normalized = normalize(actorId);
    if (normalized == null) {
      return;
    }

    request.setAttribute(ATTRIBUTE_ACTOR_ID, normalized);
    MDC.put(MDC_ACTOR_ID, normalized);
  }

  public static String resolveCorrelationId(HttpServletRequest request) {
    if (request != null) {
      String fromAttribute = normalize(asString(request.getAttribute(ATTRIBUTE_CORRELATION_ID)));
      if (fromAttribute != null) {
        return fromAttribute;
      }
    }

    String fromMdc = normalize(MDC.get(MDC_CORRELATION_ID));
    if (fromMdc != null) {
      return fromMdc;
    }

    if (request == null) {
      return null;
    }

    return normalize(request.getHeader(HeaderNames.CORRELATION_ID));
  }

  public static String normalize(String value) {
    if (value == null) {
      return null;
    }

    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  public static void clear() {
    MDC.remove(MDC_TENANT_ID);
    MDC.remove(MDC_CORRELATION_ID);
    MDC.remove(MDC_ACTOR_ID);
  }

  private static String asString(Object value) {
    return value == null ? null : value.toString();
  }
}
