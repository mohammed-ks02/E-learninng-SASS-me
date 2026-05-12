package com.school.learning.config;

import com.school.core.constants.JwtClaimNames;
import com.school.web.InternalApiSecurityFilter;
import com.school.web.TenantAccessFilter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      InternalApiSecurityFilter internalApiSecurityFilter,
      TenantAccessFilter tenantAccessFilter,
      AuthenticationEntryPoint authenticationEntryPoint,
      AccessDeniedHandler accessDeniedHandler
  ) throws Exception {
    return http
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(
                "/actuator/health",
                "/actuator/info",
                "/swagger-ui.html",
                "/swagger-ui/**",
                "/v3/api-docs/**"
            ).permitAll()
            .anyRequest().authenticated()
        )
        .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint(authenticationEntryPoint)
            .accessDeniedHandler(accessDeniedHandler)
        )
        .oauth2ResourceServer(oauth2 -> oauth2
            .authenticationEntryPoint(authenticationEntryPoint)
            .accessDeniedHandler(accessDeniedHandler)
            .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
        )
        .addFilterAfter(internalApiSecurityFilter, BearerTokenAuthenticationFilter.class)
        .addFilterAfter(tenantAccessFilter, InternalApiSecurityFilter.class)
        .build();
  }

  private static Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter scopesConverter = new JwtGrantedAuthoritiesConverter();
    return jwt -> {
      Collection<GrantedAuthority> authorities = new LinkedHashSet<>(scopesConverter.convert(jwt));
      authorities.addAll(extractRoleAuthorities(jwt));
      return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString(JwtClaimNames.SUBJECT));
    };
  }

  @SuppressWarnings("unchecked")
  private static Collection<? extends GrantedAuthority> extractRoleAuthorities(Jwt jwt) {
    Collection<GrantedAuthority> authorities = new LinkedHashSet<>();
    Object realmAccess = jwt.getClaim("realm_access");
    if (!(realmAccess instanceof Map<?, ?> realmMap)) {
      return authorities;
    }

    Object roles = realmMap.get("roles");
    if (!(roles instanceof Iterable<?> iterable)) {
      return authorities;
    }

    for (Object role : iterable) {
      authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
    }

    return authorities;
  }
}
