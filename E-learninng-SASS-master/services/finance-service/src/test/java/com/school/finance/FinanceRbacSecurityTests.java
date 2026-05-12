package com.school.finance;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import com.school.core.util.IdGenerator;
import com.school.web.AuditClient;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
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
class FinanceRbacSecurityTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("finance_db")
          .withUsername("school")
          .withPassword("test-postgres-password");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private ObjectMapper objectMapper;

  @MockBean
  private AuditClient auditClient;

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
    jdbcTemplate.update("DELETE FROM payment");
    jdbcTemplate.update("DELETE FROM invoice");
    jdbcTemplate.update("DELETE FROM fee_plan");
    jdbcTemplate.update("DELETE FROM outbox_event");
    Mockito.reset(auditClient);
  }

  @Test
  void listInvoicesAsParentReturnsOnlyOwnInvoices() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String feePlanId = createFeePlan(tenantId, accountingId, "Registration", "1200.00");
    String ownerParentId = IdGenerator.ulid();
    String otherParentId = IdGenerator.ulid();
    String ownerInvoiceId = generateInvoice(tenantId, accountingId, IdGenerator.ulid(), ownerParentId, feePlanId);
    generateInvoice(tenantId, accountingId, IdGenerator.ulid(), otherParentId, feePlanId);

    mockMvc.perform(get("/invoices")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(ownerParentId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].id").value(ownerInvoiceId))
        .andExpect(jsonPath("$.content[0].parentId").value(ownerParentId));
  }

  @Test
  void postInvoicePaymentsWithParentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(post("/invoices/{invoiceId}/payments", IdGenerator.ulid())
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "amount": 100.00,
                  "currency": "MAD",
                  "method": "CASH",
                  "paidAt": "2026-03-23T10:15:30Z"
                }
                """)
            .with(user("parent-sub", tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void getUnpaidReportWithStudentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(get("/reports/unpaid")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("student-sub", tenantId, "STUDENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  private String createFeePlan(String tenantId, String actorId, String name, String amount) throws Exception {
    MvcResult result = mockMvc.perform(post("/fee-plans")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "academicYearId": "%s",
                  "name": "%s",
                  "description": "RBAC fee plan",
                  "amount": %s,
                  "currency": "MAD",
                  "applicableTo": "ALL",
                  "dueDate": "2026-04-01"
                }
                """.formatted(IdGenerator.ulid(), name, amount))
            .with(user(actorId, tenantId, "ACCOUNTING")))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
  }

  private String generateInvoice(
      String tenantId,
      String accountingId,
      String studentId,
      String parentId,
      String feePlanId
  ) throws Exception {
    MvcResult result = mockMvc.perform(post("/invoices/generate")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "studentId": "%s",
                  "feePlanId": "%s",
                  "parentId": "%s"
                }
                """.formatted(studentId, feePlanId, parentId))
            .with(user(accountingId, tenantId, "ACCOUNTING")))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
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
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of(role))))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class TestSupportConfiguration {
    @Bean
    JwtDecoder jwtDecoder() {
      return token -> Jwt.withTokenValue(token)
          .header("alg", "none")
          .claim(JwtClaimNames.SUBJECT, IdGenerator.ulid())
          .claim(JwtClaimNames.TENANT_ID, IdGenerator.ulid())
          .build();
    }
  }
}
