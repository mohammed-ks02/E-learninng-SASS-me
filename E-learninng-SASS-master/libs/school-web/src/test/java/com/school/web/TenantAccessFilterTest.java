package com.school.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class TenantAccessFilterTest {

  private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
  private final TenantAccessFilter filter =
      new TenantAccessFilter(new ApiErrorResponseWriter(objectMapper));

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
    RequestContext.clear();
    TenantContextHolder.clear();
  }

  @Test
  void internalServiceWithoutJwtIsRejectedOnInternalEndpoint() throws Exception {
    SecurityContextHolder.getContext().setAuthentication(nonJwtInternalServiceAuthentication());

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/notifications");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(responseBody(response).get("code")).isEqualTo("UNAUTHORIZED");
  }

  @Test
  void internalServiceJwtWithoutTenantClaimCanAccessInternalEndpoint() throws Exception {
    SecurityContextHolder.getContext().setAuthentication(internalServiceJwtAuthentication(null));

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/internal/media/upload-bytes");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(chain.getRequest()).isSameAs(request);
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(request.getAttribute(RequestContext.ATTRIBUTE_ACTOR_ID)).isEqualTo("service-account-sis-service");
    assertThat(request.getAttribute(RequestContext.ATTRIBUTE_TENANT_ID)).isNull();
  }

  @Test
  void internalServiceJwtWithoutTenantClaimUsesTenantHeaderWhenPresent() throws Exception {
    SecurityContextHolder.getContext().setAuthentication(internalServiceJwtAuthentication(null));

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/internal/media/upload-bytes");
    request.addHeader(HeaderNames.TENANT_ID, "tenant-alpha");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(chain.getRequest()).isSameAs(request);
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(request.getAttribute(RequestContext.ATTRIBUTE_TENANT_ID)).isEqualTo("tenant-alpha");
  }

  @Test
  void internalServiceJwtWithoutTenantClaimIsRejectedOnNonInternalEndpoint() throws Exception {
    SecurityContextHolder.getContext().setAuthentication(internalServiceJwtAuthentication(null));

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/notifications");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(responseBody(response).get("code")).isEqualTo("TENANT_CLAIM_MISSING");
  }

  @Test
  void superAdminJwtWithoutTenantClaimCanAccessTenantCreation() throws Exception {
    SecurityContextHolder.getContext().setAuthentication(superAdminAuthentication());

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/tenants");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(chain.getRequest()).isSameAs(request);
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(request.getAttribute(RequestContext.ATTRIBUTE_ACTOR_ID)).isEqualTo("super-admin-sub");
    assertThat(request.getAttribute(RequestContext.ATTRIBUTE_TENANT_ID)).isNull();
    assertThat(TenantContextHolder.get()).isEmpty();
  }

  private PreAuthenticatedAuthenticationToken nonJwtInternalServiceAuthentication() {
    return new PreAuthenticatedAuthenticationToken(
        InternalApiSecurityFilter.INTERNAL_SERVICE_PRINCIPAL,
        "n/a",
        java.util.List.of(new SimpleGrantedAuthority("ROLE_" + InternalApiSecurityFilter.INTERNAL_SERVICE_ROLE))
    );
  }

  private JwtAuthenticationToken internalServiceJwtAuthentication(String tenantId) {
    Jwt.Builder builder = Jwt.withTokenValue("internal-service-token")
        .header("alg", "none")
        .claim(JwtClaimNames.SUBJECT, "service-account-sis-service")
        .claim("preferred_username", "service-account-sis-service")
        .claim("azp", "sis-service")
        .claim("realm_access", Map.of("roles", List.of("INTERNAL_SERVICE")));
    if (tenantId != null) {
      builder.claim(JwtClaimNames.TENANT_ID, tenantId);
    }
    Jwt jwt = builder.build();
    return new JwtAuthenticationToken(jwt, java.util.List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE")));
  }

  private JwtAuthenticationToken superAdminAuthentication() {
    Jwt jwt = Jwt.withTokenValue("super-admin-token")
        .header("alg", "none")
        .claim(JwtClaimNames.SUBJECT, "super-admin-sub")
        .claim("realm_access", Map.of("roles", List.of("SUPER_ADMIN")))
        .build();
    return new JwtAuthenticationToken(jwt, java.util.List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> responseBody(MockHttpServletResponse response) throws Exception {
    return objectMapper.readValue(response.getContentAsByteArray(), Map.class);
  }
}
