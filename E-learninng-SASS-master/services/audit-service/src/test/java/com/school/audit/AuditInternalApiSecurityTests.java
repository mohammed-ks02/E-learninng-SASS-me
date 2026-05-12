package com.school.audit;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuditInternalApiSecurityTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("audit_db")
          .withUsername("school")
          .withPassword("test-postgres-password");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @DynamicPropertySource
  static void overrideDatasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRESQL::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRESQL::getUsername);
    registry.add("spring.datasource.password", POSTGRESQL::getPassword);
    registry.add("spring.flyway.url", POSTGRESQL::getJdbcUrl);
    registry.add("spring.flyway.user", POSTGRESQL::getUsername);
    registry.add("spring.flyway.password", POSTGRESQL::getPassword);
    registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost/test-issuer");
  }

  @BeforeEach
  void cleanDatabase() {
    jdbcTemplate.execute("TRUNCATE TABLE outbox_event");
    jdbcTemplate.execute("TRUNCATE TABLE audit_log");
  }

  @Test
  void internalAuditWithoutAuthReturnsUnauthorized() throws Exception {
    mockMvc.perform(post("/internal/audit-logs")
            .contentType(APPLICATION_JSON)
            .content(validPayload("tenant-alpha")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  void internalAuditWithSchoolAdminReturnsForbidden() throws Exception {
    String tenantId = "tenant-alpha";

    mockMvc.perform(post("/internal/audit-logs")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN"))
            .content(validPayload(tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void internalAuditWithForgedTenantReturnsForbidden() throws Exception {
    mockMvc.perform(post("/internal/audit-logs")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, "tenant-alpha")
            .with(internalServiceUser("tenant-alpha"))
            .content(validPayload("tenant-beta")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
  }

  @Test
  void internalAuditWithLegitimateInternalServiceReturnsCreatedLog() throws Exception {
    String tenantId = "tenant-alpha";

    mockMvc.perform(post("/internal/audit-logs")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(internalServiceUser(tenantId))
            .content(validPayload(tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.tenantId").value(tenantId))
        .andExpect(jsonPath("$.action").value("INVOICE_PAID"));
  }

  private String validPayload(String tenantId) {
    return """
        {
          "tenantId": "%s",
          "actorId": "actor-1",
          "actorRole": "SCHOOL_ADMIN",
          "action": "INVOICE_PAID",
          "entityType": "Invoice",
          "entityId": "invoice-1",
          "correlationId": "01ARZ3NDEKTSV4RRFFQ69G5FC0",
          "serviceName": "finance-service"
        }
        """.formatted(tenantId);
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor user(
      String subject,
      String tenantId,
      String role
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of(role))))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor internalServiceUser(String tenantId) {
    return jwt().jwt(jwt -> jwt
            .subject("service-account-finance-service")
            .claim("preferred_username", "service-account-finance-service")
            .claim("azp", "finance-service")
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("INTERNAL_SERVICE"))))
        .authorities(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"));
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class TestSupportConfiguration {
    @Bean
    JwtDecoder jwtDecoder() {
      return token -> Jwt.withTokenValue(token)
          .header("alg", "none")
          .claim(JwtClaimNames.SUBJECT, "decoder")
          .claim(JwtClaimNames.TENANT_ID, "tenant-alpha")
          .build();
    }
  }
}
