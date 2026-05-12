package com.school.gateway;

import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class TenantHeaderGatewayFilter implements GlobalFilter, Ordered {
  private static final String SUPER_ADMIN = "SUPER_ADMIN";
  private static final String REALM_ACCESS = "realm_access";
  private static final String ROLES = "roles";

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    return exchange.getPrincipal()
        .ofType(Authentication.class)
        .flatMap(authentication -> {
          Jwt jwt = extractJwt(authentication);
          if (jwt == null) {
            return chain.filter(exchange).thenReturn(Boolean.TRUE);
          }

          String tenantId = GatewayRequestContext.normalize(jwt.getClaimAsString(JwtClaimNames.TENANT_ID));
          boolean superAdmin = hasRole(jwt, SUPER_ADMIN);
          if (tenantId == null && !superAdmin) {
            return writeForbidden(exchange).thenReturn(Boolean.TRUE);
          }

          ServerWebExchange mutated = exchange.mutate()
              .request(exchange.getRequest().mutate()
                  .headers(headers -> {
                    headers.remove(HeaderNames.TENANT_ID);
                    if (tenantId != null) {
                      headers.set(HeaderNames.TENANT_ID, tenantId);
                    }
                  })
                  .build())
              .build();

          if (tenantId != null) {
            mutated.getAttributes().put(GatewayRequestContext.ATTRIBUTE_TENANT_ID, tenantId);
            return chain.filter(mutated)
                .contextWrite(context -> context.put(GatewayRequestContext.MDC_TENANT_ID, tenantId))
                .thenReturn(Boolean.TRUE);
          }

          return chain.filter(mutated).thenReturn(Boolean.TRUE);
        })
        .switchIfEmpty(Mono.defer(() -> chain.filter(exchange).thenReturn(Boolean.TRUE)))
        .then();
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE + 10;
  }

  private Mono<Void> writeForbidden(ServerWebExchange exchange) {
    if (exchange.getResponse().isCommitted()) {
      return Mono.empty();
    }

    String correlationId = GatewayRequestContext.resolveCorrelationId(exchange);

    exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
    if (correlationId != null) {
      exchange.getResponse().getHeaders().set(HeaderNames.CORRELATION_ID, correlationId);
    }
    exchange.getResponse().getHeaders().setContentLength(0);
    return exchange.getResponse().setComplete();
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
}
