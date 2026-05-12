package com.school.web;

import com.school.core.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

public class InternalApiSecurityFilter extends OncePerRequestFilter {
  public static final String INTERNAL_SERVICE_ROLE = "INTERNAL_SERVICE";
  public static final String INTERNAL_SERVICE_PRINCIPAL = "internal-service";
  private static final String INTERNAL_PATH_PREFIX = "/internal/";
  private static final String CLAIM_SUB = "sub";
  private static final String CLAIM_PREFERRED_USERNAME = "preferred_username";
  private static final String CLAIM_AUTHORIZED_PARTY = "azp";
  private static final String CLAIM_CLIENT_ID = "client_id";
  private static final String SERVICE_ACCOUNT_PREFIX = "service-account-";

  private final ApiErrorResponseWriter errorResponseWriter;

  public InternalApiSecurityFilter(ApiErrorResponseWriter errorResponseWriter) {
    this.errorResponseWriter = errorResponseWriter;
  }

  @Deprecated(forRemoval = false)
  public InternalApiSecurityFilter(ApiErrorResponseWriter errorResponseWriter, String ignoredSecret) {
    this(errorResponseWriter);
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !isInternalPath(request.getRequestURI());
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

    if (!hasAuthority(authentication, "ROLE_" + INTERNAL_SERVICE_ROLE)) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.FORBIDDEN,
          ErrorCode.FORBIDDEN,
          "Internal endpoint requires INTERNAL_SERVICE authority"
      );
      return;
    }

    Jwt jwt = extractJwt(authentication);
    if (jwt == null) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.UNAUTHORIZED,
          ErrorCode.UNAUTHORIZED,
          "Authenticated principal is not a JWT"
      );
      return;
    }

    if (!isServiceAccountJwt(jwt)) {
      errorResponseWriter.write(
          request,
          response,
          HttpStatus.FORBIDDEN,
          ErrorCode.FORBIDDEN,
          "Internal endpoint requires a service-account JWT"
      );
      return;
    }

    String actorId = RequestContext.normalize(jwt.getClaimAsString(CLAIM_SUB));
    RequestContext.setActorId(request, actorId == null ? RequestContext.normalize(authentication.getName()) : actorId);
    filterChain.doFilter(request, response);
  }

  public static boolean isInternalPath(String path) {
    return path != null && path.startsWith(INTERNAL_PATH_PREFIX);
  }

  public static boolean isServiceAccountJwt(Authentication authentication) {
    Jwt jwt = extractJwt(authentication);
    return jwt != null && isServiceAccountJwt(jwt);
  }

  static boolean isServiceAccountJwt(Jwt jwt) {
    String subject = RequestContext.normalize(jwt.getClaimAsString(CLAIM_SUB));
    String preferredUsername = RequestContext.normalize(jwt.getClaimAsString(CLAIM_PREFERRED_USERNAME));
    String authorizedParty = RequestContext.normalize(jwt.getClaimAsString(CLAIM_AUTHORIZED_PARTY));
    String clientId = RequestContext.normalize(jwt.getClaimAsString(CLAIM_CLIENT_ID));

    boolean serviceAccountSubject = subject != null && subject.startsWith(SERVICE_ACCOUNT_PREFIX);
    boolean serviceAccountUsername = preferredUsername != null && preferredUsername.startsWith(SERVICE_ACCOUNT_PREFIX);
    boolean hasClientIdentity = authorizedParty != null || clientId != null;
    return (serviceAccountSubject || serviceAccountUsername) && hasClientIdentity;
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
