package com.school.web;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class ActorRoleResolver {
  private static final String REALM_ACCESS = "realm_access";
  private static final String ROLES = "roles";
  private static final String ROLE_PREFIX = "ROLE_";
  private static final Set<String> CANONICAL_ROLES = Set.of(
      "SUPER_ADMIN",
      "SCHOOL_ADMIN",
      "DIRECTION",
      "TEACHER",
      "PARENT",
      "STUDENT",
      "ACCOUNTING",
      InternalApiSecurityFilter.INTERNAL_SERVICE_ROLE
  );

  private ActorRoleResolver() {}

  public static String resolve(Authentication authentication) {
    if (authentication == null) {
      return null;
    }

    Jwt jwt = extractJwt(authentication);
    if (jwt != null) {
      String fromJwt = resolveFromJwt(jwt);
      if (fromJwt != null) {
        return fromJwt;
      }
    }

    return authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .filter(authority -> authority.startsWith(ROLE_PREFIX))
        .map(authority -> authority.substring(ROLE_PREFIX.length()))
        .map(ActorRoleResolver::normalizeRole)
        .filter(CANONICAL_ROLES::contains)
        .findFirst()
        .orElse(null);
  }

  @SuppressWarnings("unchecked")
  private static String resolveFromJwt(Jwt jwt) {
    Object realmAccess = jwt.getClaim(REALM_ACCESS);
    if (!(realmAccess instanceof Map<?, ?> realmMap)) {
      return null;
    }

    Object roles = realmMap.get(ROLES);
    if (!(roles instanceof Iterable<?> iterable)) {
      return null;
    }

    for (Object role : iterable) {
      String normalized = normalizeRole(role == null ? null : role.toString());
      if (CANONICAL_ROLES.contains(normalized)) {
        return normalized;
      }
    }

    return null;
  }

  private static String normalizeRole(String role) {
    String normalized = RequestContext.normalize(role);
    return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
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
