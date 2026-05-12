package com.school.web;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class InternalTenantClaimResolver {
  private InternalTenantClaimResolver() {
  }

  public static String requireTenantId(JwtAuthenticationToken authentication) {
    String tenantId = RequestContext.normalize(authentication.getToken().getClaimAsString("tenant_id"));
    if (tenantId == null && hasInternalServiceAuthority(authentication)) {
      tenantId = RequestContext.normalize(TenantContextHolder.get().orElse(null));
    }
    if (tenantId == null) {
      throw new DomainException(ErrorCode.TENANT_CLAIM_MISSING, "JWT is missing tenant_id");
    }
    return tenantId;
  }

  public static String requireMatchingTenant(JwtAuthenticationToken authentication, String requestedTenantId) {
    String normalizedRequestedTenantId = requireRequestedTenantId(requestedTenantId);
    String tokenTenantId = RequestContext.normalize(authentication.getToken().getClaimAsString("tenant_id"));
    if (tokenTenantId == null && hasInternalServiceAuthority(authentication)) {
      String contextualTenantId = RequestContext.normalize(TenantContextHolder.get().orElse(null));
      if (contextualTenantId != null && !contextualTenantId.equals(normalizedRequestedTenantId)) {
        throw new DomainException(ErrorCode.TENANT_MISMATCH, "tenantId does not match the authenticated tenant");
      }
      return normalizedRequestedTenantId;
    }

    String tenantId = requireTenantId(authentication);
    if (!tenantId.equals(normalizedRequestedTenantId)) {
      throw new DomainException(ErrorCode.TENANT_MISMATCH, "tenantId does not match the authenticated tenant");
    }
    return tenantId;
  }

  public static String resolveInternalTenant(Authentication authentication, String requestedTenantId) {
    String normalizedRequestedTenantId = requireRequestedTenantId(requestedTenantId);
    if (authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
      return requireMatchingTenant(jwtAuthenticationToken, normalizedRequestedTenantId);
    }
    return normalizedRequestedTenantId;
  }

  private static String requireRequestedTenantId(String requestedTenantId) {
    String normalizedRequestedTenantId = RequestContext.normalize(requestedTenantId);
    if (normalizedRequestedTenantId == null) {
      throw new DomainException(ErrorCode.TENANT_CONTEXT_REQUIRED, "tenantId is required");
    }
    return normalizedRequestedTenantId;
  }

  private static boolean hasInternalServiceAuthority(Authentication authentication) {
    return authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .anyMatch(("ROLE_" + InternalApiSecurityFilter.INTERNAL_SERVICE_ROLE)::equals);
  }
}
