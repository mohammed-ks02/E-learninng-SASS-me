package com.school.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.audit.api.AuditLogResponse;
import com.school.audit.api.InternalAuditLogRequest;
import com.school.audit.domain.AuditLog;
import com.school.audit.service.AuditLogService;
import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataAccessException;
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
class AuditServiceIntegrationTests {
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

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private AuditLogService auditLogService;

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
  void timelineByCorrelationIsPaginated() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String correlationId = "01ARZ3NDEKTSV4RRFFQ69G5FAZ";

    insertAuditLog(tenantId, "TENANT_CREATED", correlationId);
    insertAuditLog(tenantId, "PROFILE_CREATED", correlationId);

    String firstPage = mockMvc.perform(get("/audit-logs/by-correlation/{correlationId}", correlationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("page", "0")
            .queryParam("size", "1")
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andReturn()
        .getResponse()
        .getContentAsString();

    String secondPage = mockMvc.perform(get("/audit-logs/by-correlation/{correlationId}", correlationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("page", "1")
            .queryParam("size", "1")
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andReturn()
        .getResponse()
        .getContentAsString();

    LinkedHashSet<String> actions = new LinkedHashSet<>();
    actions.add(objectMapper.readTree(firstPage).get("content").get(0).get("action").asText());
    actions.add(objectMapper.readTree(secondPage).get("content").get(0).get("action").asText());
    assertThat(actions).containsExactlyInAnyOrder("TENANT_CREATED", "PROFILE_CREATED");
  }

  @Test
  void searchFiltersByActionAndDate() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String correlationId = "01ARZ3NDEKTSV4RRFFQ69G5FAZ";
    insertAuditLog(tenantId, "TENANT_CREATED", correlationId);
    insertAuditLog(tenantId, "PROFILE_UPDATED", "01ARZ3NDEKTSV4RRFFQ69G5FB0");

    mockMvc.perform(get("/audit-logs")
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("action", "TENANT_CREATED")
            .queryParam("from", Instant.now().minusSeconds(3600).toString())
            .queryParam("to", Instant.now().plusSeconds(3600).toString())
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].action").value("TENANT_CREATED"))
        .andExpect(jsonPath("$.content.length()").value(1));
  }

  @Test
  void auditTableIsAppendOnly() {
    insertAuditLogJdbc(
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "actor-1",
        "TENANT_CREATED",
        "Tenant",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        "01ARZ3NDEKTSV4RRFFQ69G5FAZ"
    );
    String id = jdbcTemplate.queryForObject("SELECT id FROM audit_log LIMIT 1", String.class);

    assertThatThrownBy(() -> jdbcTemplate.update("UPDATE audit_log SET action = 'HACKED' WHERE id = ?", id))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM audit_log WHERE id = ?", id))
        .isInstanceOf(DataAccessException.class);
  }

  @Test
  void internalInsertWithoutJwtIsUnauthorized() throws Exception {
    mockMvc.perform(post("/internal/audit-logs")
            .contentType(APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void internalInsertWithoutTenantIdIsRejected() throws Exception {
    mockMvc.perform(post("/internal/audit-logs")
            .with(internalServiceUser("tenant-alpha"))
            .contentType(APPLICATION_JSON)
        .content("""
                {
                  "actorId": "actor-1",
                  "action": "INVOICE_PAID",
                  "entityType": "Invoice",
                  "correlationId": "01ARZ3NDEKTSV4RRFFQ69G5FC0"
                }
                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.validationErrors[0].field").value("tenantId"));
  }

  @Test
  void auditSchemaEnforcesTenantAndDedupeColumnsAndCreatesOutboxTable() {
    String tenantNullable = jdbcTemplate.queryForObject(
        """
            SELECT is_nullable
            FROM information_schema.columns
            WHERE table_name = 'audit_log' AND column_name = 'tenant_id'
            """,
        String.class
    );
    String dedupeNullable = jdbcTemplate.queryForObject(
        """
            SELECT is_nullable
            FROM information_schema.columns
            WHERE table_name = 'audit_log' AND column_name = 'dedupe_key'
            """,
        String.class
    );
    Integer outboxTableCount = jdbcTemplate.queryForObject(
        """
            SELECT COUNT(*)
            FROM information_schema.tables
            WHERE table_name = 'outbox_event'
            """,
        Integer.class
    );

    assertThat(tenantNullable).isEqualTo("NO");
    assertThat(dedupeNullable).isEqualTo("NO");
    assertThat(outboxTableCount).isEqualTo(1);
  }

  @Test
  void duplicateHttpAndKafkaAuditWritesCollapseToSingleEntry() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String correlationId = "01ARZ3NDEKTSV4RRFFQ69G5FC0";

    AuditLogResponse httpResponse = insertAuditLog(
        tenantId,
        "INVOICE_PAID",
        correlationId,
        "finance-service"
    );
    AuditLogResponse kafkaResponse = auditLogService.record(new InternalAuditLogRequest(
        tenantId,
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        objectMapper.readTree("{\"status\":\"OPEN\"}"),
        objectMapper.readTree("{\"status\":\"PAID\"}"),
        correlationId,
        "finance-events"
    ));

    assertThat(kafkaResponse.id()).isEqualTo(httpResponse.id());
    assertThat(jdbcTemplate.queryForObject(
        "SELECT dedupe_key FROM audit_log WHERE id = ?",
        String.class,
        httpResponse.id()
    )).isNotBlank();
    assertThat(jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM audit_log WHERE correlation_id = ?",
        Integer.class,
        correlationId
    )).isEqualTo(1);
  }

  @Test
  void internalInsertCreatesAuditOutboxEvent() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    AuditLogResponse response = insertAuditLog(tenantId, "PROFILE_UPDATED", "01ARZ3NDEKTSV4RRFFQ69G5FD0", "people-service");

    Integer outboxCount = jdbcTemplate.queryForObject(
        """
            SELECT COUNT(*)
            FROM outbox_event
            WHERE tenant_id = ?
              AND aggregate_id = ?
              AND aggregate_type = 'AuditLog'
              AND event_type = 'AuditRecordCreated'
            """,
        Integer.class,
        tenantId,
        response.id()
    );
    String payload = jdbcTemplate.queryForObject(
        "SELECT payload FROM outbox_event WHERE aggregate_id = ?",
        String.class,
        response.id()
    );

    assertThat(outboxCount).isEqualTo(1);
    assertThat(payload).contains("AuditRecordCreated");
    assertThat(payload).contains(response.id());
    assertThat(payload).contains(tenantId);
  }

  private AuditLogResponse insertAuditLog(
      String tenantId,
      String action,
      String correlationId,
      String serviceName
  ) throws Exception {
    String response = mockMvc.perform(post("/internal/audit-logs")
            .with(internalServiceUser(tenantId))
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "tenantId": "%s",
                  "actorId": "actor-1",
                  "actorRole": "SCHOOL_ADMIN",
                  "action": "%s",
                  "entityType": "Invoice",
                  "entityId": "01ARZ3NDEKTSV4RRFFQ69G5FB1",
                  "beforeState": { "status": "OPEN" },
                  "afterState": { "status": "PAID" },
                  "correlationId": "%s",
                  "serviceName": "%s"
                }
                """.formatted(tenantId, action, correlationId, serviceName)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andReturn()
        .getResponse()
        .getContentAsString();
    return objectMapper.readValue(response, AuditLogResponse.class);
  }

  private AuditLogResponse insertAuditLog(String tenantId, String action, String correlationId) throws Exception {
    return insertAuditLog(tenantId, action, correlationId, "tenant-service");
  }

  private void insertAuditLogJdbc(
      String tenantId,
      String actorId,
      String action,
      String entityType,
      String entityId,
      String correlationId
  ) {
    jdbcTemplate.update(
        """
            INSERT INTO audit_log (
              id, tenant_id, actor_id, action, entity_type, entity_id,
              correlation_id, occurred_at, service_name, dedupe_key
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, NOW(), ?, ?)
            """,
        "01ARZ3NDEKTSV4RRFFQ69G5FB2",
        tenantId,
        actorId,
        action,
        entityType,
        entityId,
        correlationId,
        "tenant-service",
        AuditLog.dedupeKey(tenantId, actorId, null, action, entityType, entityId, null, null, correlationId)
    );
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
          .claim(JwtClaimNames.TENANT_ID, "01ARZ3NDEKTSV4RRFFQ69G5FAV")
          .build();
    }
  }
}
