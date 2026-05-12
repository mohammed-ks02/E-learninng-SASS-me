package com.school.tenant;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TenantInternalApiSecurityTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("tenant_db")
          .withUsername("school")
          .withPassword("test-postgres-password");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private ObjectMapper objectMapper;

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
    jdbcTemplate.update("DELETE FROM outbox_event");
    jdbcTemplate.update("DELETE FROM tenant_settings");
    jdbcTemplate.update("DELETE FROM class_group");
    jdbcTemplate.update("DELETE FROM level");
    jdbcTemplate.update("DELETE FROM subject");
    jdbcTemplate.update("DELETE FROM academic_year");
    jdbcTemplate.update("DELETE FROM tenant");
  }

  @Test
  void internalTenantStatusWithoutAuthReturnsUnauthorized() throws Exception {
    mockMvc.perform(get("/internal/tenants/{tenantId}/status", "tenant-1"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  void internalTenantStatusWithSchoolAdminReturnsForbidden() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    mockMvc.perform(get("/internal/tenants/{tenantId}/status", tenantId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void internalTenantStatusWithForgedTenantReturnsForbidden() throws Exception {
    String alphaTenantId = createTenant("Alpha School", "alpha-school");
    String betaTenantId = createTenant("Beta School", "beta-school");

    mockMvc.perform(get("/internal/tenants/{tenantId}/status", betaTenantId)
            .header(HeaderNames.TENANT_ID, alphaTenantId)
            .with(internalServiceUser(alphaTenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
  }

  @Test
  void internalTenantStatusWithLegitimateInternalServiceReturnsTenant() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    mockMvc.perform(get("/internal/tenants/{tenantId}/status", tenantId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(internalServiceUser(tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.tenantId").value(tenantId))
        .andExpect(jsonPath("$.status").value("ACTIVE"));
  }

  @Test
  void internalTenantSettingsWithoutAuthReturnsUnauthorized() throws Exception {
    mockMvc.perform(get("/internal/tenants/{tenantId}/settings/{key}", "tenant-1", "attendance.alert.threshold"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  void internalTenantSettingsWithSchoolAdminReturnsForbidden() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");
    upsertSettings(tenantId);

    mockMvc.perform(get("/internal/tenants/{tenantId}/settings/{key}", tenantId, "attendance.alert.threshold")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void internalTenantSettingsWithForgedTenantReturnsForbidden() throws Exception {
    String alphaTenantId = createTenant("Alpha School", "alpha-school");
    String betaTenantId = createTenant("Beta School", "beta-school");
    upsertSettings(alphaTenantId);

    mockMvc.perform(get("/internal/tenants/{tenantId}/settings/{key}", betaTenantId, "attendance.alert.threshold")
            .header(HeaderNames.TENANT_ID, alphaTenantId)
            .with(internalServiceUser(alphaTenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
  }

  @Test
  void internalTenantSettingsWithLegitimateInternalServiceReturnsValue() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");
    upsertSettings(tenantId);

    mockMvc.perform(get("/internal/tenants/{tenantId}/settings/{key}", tenantId, "attendance.alert.threshold")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(internalServiceUser(tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tenantId").value(tenantId))
        .andExpect(jsonPath("$.key").value("attendance.alert.threshold"))
        .andExpect(jsonPath("$.value").value("3"));
  }

  private String createTenant(String name, String slug) throws Exception {
    MvcResult result = mockMvc.perform(post("/tenants")
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "name": "%s",
                  "slug": "%s"
                }
                """.formatted(name, slug))
            .with(user("super-admin", null, "SUPER_ADMIN")))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
  }

  private void upsertSettings(String tenantId) throws Exception {
    mockMvc.perform(put("/tenants/{id}/settings", tenantId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "settings": [
                    {
                      "key": "attendance.alert.threshold",
                      "value": "3"
                    }
                  ]
                }
                """)
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isOk());
  }

  private String responseId(MvcResult result) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get("id").asText();
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor user(
      String subject,
      String tenantId,
      String role
  ) {
    return jwt().jwt(jwt -> {
          jwt.subject(subject);
          if (tenantId != null) {
            jwt.claim(JwtClaimNames.TENANT_ID, tenantId);
          }
          jwt.claim("realm_access", Map.of("roles", List.of(role)));
        })
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor internalServiceUser(String tenantId) {
    return jwt().jwt(jwt -> jwt
            .subject("service-account-tenant-service")
            .claim("preferred_username", "service-account-tenant-service")
            .claim("azp", "tenant-service")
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
          .claim(JwtClaimNames.TENANT_ID, "tenant-test")
          .build();
    }
  }
}
