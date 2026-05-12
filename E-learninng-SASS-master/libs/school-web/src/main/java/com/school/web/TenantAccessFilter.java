package com.school.web;

import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import com.school.core.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

public class TenantAccessFilter extends OncePerRequestFilter {
  private static final String SUPER_ADMIN = "SUPER_ADMIN";
  private static final String REALM_ACCESS = "realm_access";
  private static final String ROLES = "roles";

  private final ApiErrorResponseWriter errorResponseWriter;

  public TenantAccessFilter(ApiErrorResponseWriter errorResponseWriter) {
    this.errorResponseWriter = errorResponseWriter;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI();
    return HttpMethod.OPTIONS.matches(request.getMethod())
        || path.equals("/actuator")
        || path.startsWith("/actuator/")
        || path.equals("/swagger-ui.html")
        || path.startsWith("/swagger-ui/")
        || path.equals("/v3/api-docs")
        || path.startsWith("/v3/api-docs/")
        || path.equals("/error");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request,
      HttpServletResponse response,
      FilterChain filterChain
  ) throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.UNAUTHORIZED,
          ErrorCode.UNAUTHORIZED,
          "Authentication is required"
      );
      return;
    }

    Jwt jwt = extractJwt(authentication);
    boolean internalService = hasAuthority(authentication, "ROLE_INTERNAL_SERVICE");
    String requestPath = request.getRequestURI();
    boolean internalPath = InternalApiSecurityFilter.isInternalPath(requestPath);
    String requestedTenantId = RequestContext.normalize(request.getHeader(HeaderNames.TENANT_ID));
    String actorId = RequestContext.normalize(authentication.getName());

    if (jwt == null) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.UNAUTHORIZED,
          ErrorCode.UNAUTHORIZED,
          internalService && internalPath
              ? "JWT is required for this internal endpoint"
              : "Authenticated principal is not a JWT"
      );
      return;
    }

    String jwtActorId = RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.SUBJECT));
    RequestContext.setActorId(request, jwtActorId == null ? actorId : jwtActorId);

    String tokenTenantId = RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.TENANT_ID));
    boolean superAdmin = hasRole(jwt, SUPER_ADMIN);

    if (tokenTenantId == null && !superAdmin && !(internalPath && internalService)) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.UNAUTHORIZED,
          ErrorCode.TENANT_CLAIM_MISSING,
          "JWT is missing tenant_id"
      );
      return;
    }

    if (!superAdmin
        && requestedTenantId != null
        && tokenTenantId != null
        && !requestedTenantId.equals(tokenTenantId)) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.FORBIDDEN,
          ErrorCode.TENANT_MISMATCH,
          "X-Tenant-Id does not match the authenticated tenant"
      );
      return;
    }

    String effectiveTenantId;
    if (superAdmin) {
      effectiveTenantId = requestedTenantId == null ? tokenTenantId : requestedTenantId;
    } else if (tokenTenantId != null) {
      effectiveTenantId = tokenTenantId;
    } else if (internalPath && internalService) {
      effectiveTenantId = requestedTenantId;
    } else {
      effectiveTenantId = null;
    }

    if (effectiveTenantId != null) {
      RequestContext.setTenantId(request, effectiveTenantId);
      TenantContextHolder.set(effectiveTenantId);
    }
    filterChain.doFilter(request, response);
  }

  @SuppressWarnings("unchecked")
  private static boolean hasRole(Jwt jwt, String expectedRole) {
    List<String> directRoles = jwt.getClaimAsStringList(ROLES);
    if (directRoles != null && directRoles.contains(expectedRole)) {
      return true;
    }

    Object realmAccess = jwt.getClaim(REALM_ACCESS);
    if (!(realmAccess instanceof Map<?, ?> realmMap)) {
      return false;
    }

    Object roles = realmMap.get(ROLES);
    if (!(roles instanceof Iterable<?> iterable)) {
      return false;
    }

    for (Object role : iterable) {
      if (expectedRole.equals(String.valueOf(role))) {
        return true;
      }
    }

    return false;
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

  private static boolean hasAuthority(Authentication authentication, String expectedAuthority) {
    return authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .anyMatch(expectedAuthority::equals);
  }
}
