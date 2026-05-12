package com.school.people.service;

import com.school.core.constants.JwtClaimNames;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.people.domain.Profile;
import com.school.people.repository.ProfileRepository;
import com.school.web.RequestContext;
import com.school.web.TenantContextHolder;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CurrentActorService {
  private final ProfileRepository profileRepository;

  public CurrentActorService(ProfileRepository profileRepository) {
    this.profileRepository = profileRepository;
  }

  public String tenantId() {
    return TenantContextHolder.getOrThrow();
  }

  public String subject() {
    Authentication authentication = requireAuthentication();
    Jwt jwt = extractJwt(authentication);
    String subject = jwt == null ? RequestContext.normalize(authentication.getName())
        : RequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.SUBJECT));
    if (subject == null) {
      throw new DomainException(ErrorCode.UNAUTHORIZED, "Authenticated principal is missing sub");
    }
    return subject;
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
        .collect(java.util.stream.Collectors.toSet());
    return requireAuthentication().getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .anyMatch(expected::contains);
  }

  public Profile currentProfile() {
    return profileRepository.findByTenantIdAndKeycloakUserId(tenantId(), subject())
        .orElseThrow(() -> new DomainException(ErrorCode.FORBIDDEN, "Current user has no profile in tenant"));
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
