package com.school.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class TenantIntegrationTests {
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
  void createTenantReturnsCreatedAndPersistsTenantAndOutbox() throws Exception {
    MvcResult result = mockMvc.perform(post("/tenants")
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "name": "Alpha School",
                  "slug": "alpha-school",
                  "plan": "PRO",
                  "contactEmail": "admin@alpha.com"
                }
                """)
            .with(superAdmin("super-admin")))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/tenants/")))
        .andExpect(jsonPath("$.id").exists())
        .andExpect(jsonPath("$.name").value("Alpha School"))
        .andExpect(jsonPath("$.slug").value("alpha-school"))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andReturn();

    String tenantId = responseId(result);

    Integer tenantCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM tenant WHERE id = ? AND slug = 'alpha-school'",
        Integer.class,
        tenantId
    );
    Integer outboxCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'TENANT_CREATED'",
        Integer.class,
        tenantId
    );

    assertThat(tenantCount).isEqualTo(1);
    assertThat(outboxCount).isEqualTo(1);
  }

  @Test
  void createTenantWithEmptyBodyReturnsValidationErrors() throws Exception {
    mockMvc.perform(post("/tenants")
            .contentType(APPLICATION_JSON)
            .content("{}")
            .with(superAdmin("super-admin")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.validationErrors[?(@.field=='name')].message")
            .value(org.hamcrest.Matchers.hasItem("name is required")))
        .andExpect(jsonPath("$.validationErrors[?(@.field=='slug')].message")
            .value(org.hamcrest.Matchers.hasItem("slug is required")))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void schoolAdminCannotReadOtherTenantSettings() throws Exception {
    String alphaTenantId = createTenant("Alpha School", "alpha-school");
    String betaTenantId = createTenant("Beta School", "beta-school");

    mockMvc.perform(get("/tenants/{id}/settings", betaTenantId)
            .header(HeaderNames.TENANT_ID, alphaTenantId)
            .with(schoolAdmin("alpha-admin", alphaTenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void schoolAdminCanReadTenantSettingsAsPagedResult() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    mockMvc.perform(put("/tenants/{id}/settings", tenantId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "settings": [
                    {
                      "key": "attendance.alert.threshold",
                      "value": "3"
                    },
                    {
                      "key": "branding.primaryColor",
                      "value": "#004d40"
                    }
                  ]
                }
                """)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isOk());

    mockMvc.perform(get("/tenants/{id}/settings", tenantId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("page", "0")
            .queryParam("size", "1")
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].key").value("attendance.alert.threshold"))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2));
  }

  @Test
  void schoolAdminCanCreateAcademicStructureAndReadItBack() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    MvcResult yearResult = mockMvc.perform(post("/academic-years")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "name": "2026-2027",
                  "startDate": "2026-09-01",
                  "endDate": "2027-06-30",
                  "active": true
                }
                """)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.tenantId").value(tenantId))
        .andReturn();

    String yearId = responseId(yearResult);

    MvcResult levelResult = mockMvc.perform(post("/academic-years/{yearId}/levels", yearId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "name": "Grade 1",
                  "orderIndex": 1
                }
                """)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.academicYearId").value(yearId))
        .andReturn();

    String levelId = responseId(levelResult);

    mockMvc.perform(post("/levels/{levelId}/classes", levelId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "name": "1A",
                  "capacity": 30,
                  "room": "R-101"
                }
                """)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.levelId").value(levelId));

    mockMvc.perform(get("/academic-years")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(yearId))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1));

    mockMvc.perform(get("/academic-years/{yearId}/levels", yearId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(levelId))
        .andExpect(jsonPath("$.totalElements").value(1));

    mockMvc.perform(get("/levels/{levelId}/classes", levelId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].name").value("1A"))
        .andExpect(jsonPath("$.totalElements").value(1));

    Integer yearCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM academic_year WHERE tenant_id = ?",
        Integer.class,
        tenantId
    );
    Integer levelCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM level WHERE tenant_id = ?",
        Integer.class,
        tenantId
    );
    Integer classCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM class_group WHERE tenant_id = ?",
        Integer.class,
        tenantId
    );
    Integer structureOutboxCount = jdbcTemplate.queryForObject(
        """
            SELECT COUNT(*)
            FROM outbox_event
            WHERE tenant_id = ?
              AND event_type IN ('ACADEMIC_YEAR_CREATED', 'LEVEL_CREATED', 'CLASS_GROUP_CREATED')
            """,
        Integer.class,
        tenantId
    );

    assertThat(yearCount).isEqualTo(1);
    assertThat(levelCount).isEqualTo(1);
    assertThat(classCount).isEqualTo(1);
    assertThat(structureOutboxCount).isEqualTo(3);
  }

  @Test
  void changeStatusCreatesOutboxEvent() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    mockMvc.perform(patch("/tenants/{id}/status", tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "status": "SUSPENDED"
                }
                """)
            .with(superAdmin("super-admin")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SUSPENDED"))
        .andExpect(header().exists(HeaderNames.CORRELATION_ID));

    Integer eventCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'TENANT_STATUS_CHANGED'",
        Integer.class,
        tenantId
    );
    String payload = jdbcTemplate.queryForObject(
        "SELECT payload FROM outbox_event WHERE tenant_id = ? AND event_type = 'TENANT_STATUS_CHANGED'",
        String.class,
        tenantId
    );

    assertThat(eventCount).isEqualTo(1);
    assertThat(payload).contains("\"status\":\"ACTIVE\"");
    assertThat(payload).contains("\"status\":\"SUSPENDED\"");
  }

  @Test
  void internalTenantStatusRequiresInternalServiceJwtAndReturnsCurrentStatus() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    mockMvc.perform(get("/internal/tenants/{tenantId}/status", tenantId))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.correlationId").exists());

    mockMvc.perform(get("/internal/tenants/{tenantId}/status", tenantId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(internalService("tenant-service", tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.tenantId").value(tenantId))
        .andExpect(jsonPath("$.status").value("ACTIVE"));
  }

  @Test
  void academicYearsRejectOversizedPageSize() throws Exception {
    String tenantId = createTenant("Alpha School", "alpha-school");

    mockMvc.perform(get("/academic-years")
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("size", "200")
            .with(schoolAdmin("alpha-admin", tenantId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.message").value("Max page size is 100"))
        .andExpect(jsonPath("$.validationErrors[0].field").value("size"))
        .andExpect(jsonPath("$.correlationId").exists());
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
            .with(superAdmin("super-admin")))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
  }

  private String responseId(MvcResult result) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get("id").asText();
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor superAdmin(String subject) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim("realm_access", Map.of("roles", List.of("SUPER_ADMIN"))))
        .authorities(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor schoolAdmin(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("SCHOOL_ADMIN"))))
        .authorities(new SimpleGrantedAuthority("ROLE_SCHOOL_ADMIN"));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor internalService(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject("service-account-" + subject)
            .claim("preferred_username", "service-account-" + subject)
            .claim("azp", subject)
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
          .claim(JwtClaimNames.TENANT_ID, "test-tenant")
          .build();
    }
  }
}
