package com.school.tenant.service;

import com.school.core.constants.JwtClaimNames;
import com.school.web.ActorRoleResolver;
import com.school.web.RequestContext;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class RequestAuditContext {

  public String actorId() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null) {
      throw new IllegalStateException("No authenticated actor in security context");
    }

    Jwt jwt = extractJwt(authentication);
    String actorId = null;
    if (jwt != null) {
      actorId = RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.SUBJECT));
    }
    if (actorId == null) {
      actorId = RequestContext.normalize(authentication.getName());
    }
    if (actorId == null) {
      throw new IllegalStateException("Authenticated actor is missing sub claim");
    }
    return actorId;
  }

  public String correlationId() {
    String correlationId = RequestContext.normalize(MDC.get(RequestContext.MDC_CORRELATION_ID));
    if (correlationId != null) {
      return correlationId;
    }

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    Jwt jwt = authentication == null ? null : extractJwt(authentication);
    if (jwt == null) {
      return null;
    }

    return RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.CORRELATION_ID));
  }

  public String actorRole() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    return ActorRoleResolver.resolve(authentication);
  }

  private static Jwt extractJwt(Authentication authentication) {
    if (authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
      return jwtAuthenticationToken.getToken();
    }
    if (authentication.getPrincipal() instanceof Jwt jwt) {
      return jwt;
    }
    return null;
  }
}
