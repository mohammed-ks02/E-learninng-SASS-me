package com.school.web;

import com.school.core.constants.HeaderNames;
import com.school.core.util.IdGenerator;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

public class RequestContextFilter extends OncePerRequestFilter {
  private static final Logger LOGGER = LoggerFactory.getLogger(RequestContextFilter.class);
  public static final String MDC_CORRELATION_ID = RequestContext.MDC_CORRELATION_ID;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request,
      HttpServletResponse response,
      FilterChain filterChain
  ) throws ServletException, IOException {
    String correlationId = RequestContext.normalize(request.getHeader(HeaderNames.CORRELATION_ID));
    if (correlationId == null) {
      correlationId = IdGenerator.ulid();
    }

    RequestContext.setCorrelationId(request, response, correlationId);
    LOGGER.debug("Request [{}] [{}] correlation=[{}]", request.getMethod(), request.getRequestURI(), correlationId);

    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(RequestContext.MDC_TENANT_ID);
      MDC.remove(RequestContext.MDC_CORRELATION_ID);
      MDC.remove(RequestContext.MDC_ACTOR_ID);
      TenantContextHolder.clear();
    }
  }
}
