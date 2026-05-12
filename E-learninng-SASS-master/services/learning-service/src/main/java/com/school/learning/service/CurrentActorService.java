package com.school.learning.service;

import com.school.core.constants.JwtClaimNames;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.web.RequestContext;
import com.school.web.TenantContextHolder;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CurrentActorService {

  public String tenantId() {
    return TenantContextHolder.getOrThrow();
  }

  public String subject() {
    Authentication authentication = requireAuthentication();
    Jwt jwt = extractJwt(authentication);
    String subject = jwt == null
        ? RequestContext.normalize(authentication.getName())
        : RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.PROFILE_ID));
    if (subject == null && jwt != null) {
      subject = RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.SUBJECT));
    }
    if (subject == null) {
      throw new DomainException(ErrorCode.UNAUTHORIZED, "Authenticated principal is missing sub");
    }
    return subject;
  }

  public String bearerToken() {
    Jwt jwt = extractJwt(requireAuthentication());
    if (jwt == null) {
      throw new DomainException(ErrorCode.UNAUTHORIZED, "Authenticated principal is not a JWT");
    }
    return jwt.getTokenValue();
  }

  public boolean hasRole(String role) {
    String authority = "ROLE_" + role;
    return requireAuthentication().getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .anyMatch(authority::equals);
  }

  public boolean hasAnyRole(String... roles) {
    Set<String> expected = java.util.Arrays.stream(roles)
        .map(role -> "ROLE_" + role)
        .collect(Collectors.toSet());
    return requireAuthentication().getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .anyMatch(expected::contains);
  }

  private Authentication requireAuthentication() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new DomainException(ErrorCode.UNAUTHORIZED, "Authentication is required");
    }
    return authentication;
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
