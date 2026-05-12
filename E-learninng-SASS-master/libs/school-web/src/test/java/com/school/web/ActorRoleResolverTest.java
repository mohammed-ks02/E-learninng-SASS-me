package com.school.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class ActorRoleResolverTest {

  @Test
  void prefersCanonicalRealmRoleOverDefaultRealmRole() {
    Jwt jwt = Jwt.withTokenValue("token")
        .header("alg", "none")
        .claim("sub", "user-1")
        .claim("realm_access", Map.of("roles", List.of("default-roles-school-saas", "SCHOOL_ADMIN")))
        .build();
    JwtAuthenticationToken authentication = new JwtAuthenticationToken(
        jwt,
        List.of(
            new SimpleGrantedAuthority("ROLE_default-roles-school-saas"),
            new SimpleGrantedAuthority("ROLE_SCHOOL_ADMIN")
        )
    );

    assertThat(ActorRoleResolver.resolve(authentication)).isEqualTo("SCHOOL_ADMIN");
  }

  @Test
  void fallsBackToCanonicalAuthorityWhenJwtClaimIsUnavailable() {
    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
        "internal-service",
        "n/a",
        List.of(
            new SimpleGrantedAuthority("ROLE_default-roles-school-saas"),
            new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE")
        )
    );

    assertThat(ActorRoleResolver.resolve(authentication)).isEqualTo("INTERNAL_SERVICE");
  }

  @Test
  void returnsNullWhenNoCanonicalRoleExists() {
    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
        "user-1",
        "n/a",
        List.of(new SimpleGrantedAuthority("ROLE_default-roles-school-saas"))
    );

    assertThat(ActorRoleResolver.resolve(authentication)).isNull();
  }
}
