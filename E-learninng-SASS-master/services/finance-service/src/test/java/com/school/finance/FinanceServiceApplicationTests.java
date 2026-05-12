package com.school.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;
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
import com.school.finance.service.OverdueDetectionJob;
import com.school.finance.service.ReceiptMediaClient;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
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
class FinanceServiceApplicationTests {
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

  @MockBean
  private ReceiptMediaClient receiptMediaClient;

  @Autowired
  private OverdueDetectionJob overdueDetectionJob;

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
    Mockito.reset(auditClient, receiptMediaClient);
    Mockito.when(receiptMediaClient.uploadReceiptPdf(anyString(), anyString(), anyString(), any(), anyString(), anyString()))
        .thenReturn(new ReceiptMediaClient.UploadResult(IdGenerator.ulid(), "http://localhost:8086/media/receipt.pdf"));
  }

  @Test
  void createFeePlanGenerateInvoiceAndFullPaymentMarkInvoicePaidAndAuditTransition() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();

    String feePlanId = createFeePlan(tenantId, accountingId, "Registration", "1200.00");
    String invoiceId = generateInvoice(tenantId, accountingId, studentId, parentId, feePlanId);

    mockMvc.perform(post("/invoices/{invoiceId}/payments", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "amount": 1200.00,
                  "currency": "MAD",
                  "method": "CASH",
                  "reference": "RCPT-001",
                  "paidAt": "2026-03-23T10:15:30Z"
                }
                """)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.invoiceId").value(invoiceId))
        .andExpect(jsonPath("$.method").value("CASH"));

    mockMvc.perform(get("/invoices/{id}", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.status").value("PAID"))
        .andExpect(jsonPath("$.parentId").value(parentId));

    String invoiceStatus = jdbcTemplate.queryForObject(
        "SELECT status FROM invoice WHERE tenant_id = ? AND id = ?",
        String.class,
        tenantId,
        invoiceId
    );
    Integer invoiceIssuedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'InvoiceIssued'",
        Integer.class,
        tenantId
    );
    Integer paymentReceivedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'PaymentReceived'",
        Integer.class,
        tenantId
    );
    Integer receiptGeneratedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'ReceiptGenerated'",
        Integer.class,
        tenantId
    );
    String receiptMediaId = jdbcTemplate.queryForObject(
        "SELECT receipt_media_id FROM payment WHERE tenant_id = ? ORDER BY created_at DESC LIMIT 1",
        String.class,
        tenantId
    );

    assertThat(invoiceStatus).isEqualTo("PAID");
    assertThat(invoiceIssuedCount).isEqualTo(1);
    assertThat(paymentReceivedCount).isEqualTo(1);
    assertThat(receiptGeneratedCount).isEqualTo(1);
    assertThat(receiptMediaId).isNotBlank();

    ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
    verify(auditClient, atLeast(3)).record(captor.capture());
    AuditEntry paymentAudit = captor.getAllValues().stream()
        .filter(entry -> "PAYMENT_RECORDED".equals(entry.action()))
        .findFirst()
        .orElseThrow();

    @SuppressWarnings("unchecked")
    Map<String, Object> before = (Map<String, Object>) paymentAudit.beforeState();
    @SuppressWarnings("unchecked")
    Map<String, Object> after = (Map<String, Object>) paymentAudit.afterState();
    assertThat(before.get("status")).isEqualTo("ISSUED");
    assertThat(after.get("status")).isEqualTo("PAID");

    ArgumentCaptor<byte[]> pdfCaptor = ArgumentCaptor.forClass(byte[].class);
    verify(receiptMediaClient).uploadReceiptPdf(
        anyString(),
        anyString(),
        anyString(),
        pdfCaptor.capture(),
        anyString(),
        anyString()
    );
    assertThat(new String(pdfCaptor.getValue(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
  }

  @Test
  void partialPaymentMarksInvoicePartiallyPaid() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();

    String feePlanId = createFeePlan(tenantId, accountingId, "Monthly tuition", "1500.00");
    String invoiceId = generateInvoice(tenantId, accountingId, studentId, parentId, feePlanId);

    mockMvc.perform(post("/invoices/{invoiceId}/payments", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "amount": 500.00,
                  "currency": "MAD",
                  "method": "BANK_TRANSFER",
                  "reference": "TRX-123",
                  "paidAt": "2026-03-23T11:00:00Z"
                }
                """)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.amount").value(500.0));

    mockMvc.perform(get("/invoices/{id}", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PARTIALLY_PAID"));
  }

  @Test
  void parentCannotReadInvoiceOfAnotherParent() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String ownerParentId = IdGenerator.ulid();
    String otherParentId = IdGenerator.ulid();

    String feePlanId = createFeePlan(tenantId, accountingId, "Exam fee", "300.00");
    String invoiceId = generateInvoice(tenantId, accountingId, studentId, ownerParentId, feePlanId);

    mockMvc.perform(get("/invoices/{id}", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parentUser(otherParentId, tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void listFeePlansAndPaymentsReturnPaginatedResponses() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();

    createFeePlan(tenantId, accountingId, "Registration", "1200.00");
    String secondFeePlanId = createFeePlan(tenantId, accountingId, "Transport", "450.00");
    String invoiceId = generateInvoice(tenantId, accountingId, studentId, parentId, secondFeePlanId);

    mockMvc.perform(post("/invoices/{invoiceId}/payments", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "amount": 450.00,
                  "currency": "MAD",
                  "method": "ONLINE",
                  "reference": "POS-001",
                  "paidAt": "2026-03-23T12:00:00Z"
                }
                """)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isCreated());

    mockMvc.perform(get("/fee-plans")
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "1")
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2));

    mockMvc.perform(get("/invoices/{invoiceId}/payments", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "1")
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].invoiceId").value(invoiceId))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @Test
  void generateInvoiceWithSameIdempotencyKeyReturnsSameInvoice() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String feePlanId = createFeePlan(tenantId, accountingId, "Annual fee", "900.00");
    String idempotencyKey = "idem-" + IdGenerator.ulid();

    MvcResult firstResult = mockMvc.perform(post("/invoices/generate")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "studentId": "%s",
                  "feePlanId": "%s",
                  "parentId": "%s",
                  "idempotencyKey": "%s"
                }
                """.formatted(studentId, feePlanId, parentId, idempotencyKey))
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isCreated())
        .andReturn();

    String firstInvoiceId = responseId(firstResult);

    MvcResult secondResult = mockMvc.perform(post("/invoices/generate")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "studentId": "%s",
                  "feePlanId": "%s",
                  "parentId": "%s",
                  "idempotencyKey": "%s"
                }
                """.formatted(studentId, feePlanId, parentId, idempotencyKey))
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andReturn();

    String secondInvoiceId = responseId(secondResult);
    Integer invoiceCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM invoice WHERE tenant_id = ? AND idempotency_key = ?",
        Integer.class,
        tenantId,
        idempotencyKey
    );
    assertThat(firstInvoiceId).isEqualTo(secondInvoiceId);
    assertThat(invoiceCount).isEqualTo(1);
  }

  @Test
  void overdueDetectionJobMarksIssuedInvoiceOverdue() {
    String tenantId = IdGenerator.ulid();
    String feePlanId = IdGenerator.ulid();
    String invoiceId = IdGenerator.ulid();

    jdbcTemplate.update(
        """
            INSERT INTO fee_plan (
              id, tenant_id, academic_year_id, name, amount, currency, due_date, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
            """,
        feePlanId,
        tenantId,
        IdGenerator.ulid(),
        "Tuition",
        new java.math.BigDecimal("1200.00"),
        "MAD",
        LocalDate.now().minusDays(1)
    );
    jdbcTemplate.update(
        """
            INSERT INTO invoice (
              id, tenant_id, student_id, parent_id, fee_plan_id, amount, currency,
              status, due_date, issued_at, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, 'ISSUED', ?, NOW(), NOW(), NOW())
            """,
        invoiceId,
        tenantId,
        IdGenerator.ulid(),
        IdGenerator.ulid(),
        feePlanId,
        new java.math.BigDecimal("1200.00"),
        "MAD",
        LocalDate.now().minusDays(1)
    );

    overdueDetectionJob.detectOverdue();

    String statusValue = jdbcTemplate.queryForObject(
        "SELECT status FROM invoice WHERE tenant_id = ? AND id = ?",
        String.class,
        tenantId,
        invoiceId
    );
    Integer overdueEvents = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'PaymentOverdue'",
        Integer.class,
        tenantId,
        invoiceId
    );
    assertThat(statusValue).isEqualTo("OVERDUE");
    assertThat(overdueEvents).isEqualTo(1);
  }

  @Test
  void reportExportsReturnCsv() throws Exception {
    String tenantId = IdGenerator.ulid();
    String accountingId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String feePlanId = createFeePlan(tenantId, accountingId, "Transport", "450.00");
    String invoiceId = generateInvoice(tenantId, accountingId, studentId, parentId, feePlanId);

    mockMvc.perform(post("/invoices/{invoiceId}/payments", invoiceId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "amount": 450.00,
                  "currency": "MAD",
                  "method": "ONLINE",
                  "reference": "PAY-CSV",
                  "paidAt": "2026-03-23T12:00:00Z"
                }
                """)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isCreated());

    mockMvc.perform(get("/reports/unpaid/export")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", "attachment; filename=\"unpaid-invoices.csv\""))
        .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
        .andExpect(result -> assertThat(result.getResponse().getContentAsString())
            .contains("tenant_id,invoice_id,student_id,amount,currency,status,due_date,issued_at"));

    mockMvc.perform(get("/reports/collections/export")
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("from", "2026-03-01T00:00:00Z")
            .param("to", "2026-03-31T23:59:59Z")
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", "attachment; filename=\"collections.csv\""))
        .andExpect(result -> assertThat(result.getResponse().getContentAsString())
            .contains("payment_id,invoice_id,student_id,amount,currency,method,paid_at,reference")
            .contains(invoiceId)
            .contains(studentId));
  }

  private String createFeePlan(String tenantId, String actorId, String name, String amount) throws Exception {
    MvcResult result = mockMvc.perform(post("/fee-plans")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "academicYearId": "%s",
                  "name": "%s",
                  "description": "Finance baseline fee plan",
                  "amount": %s,
                  "currency": "MAD",
                  "applicableTo": "ALL",
                  "dueDate": "2026-04-01"
                }
                """.formatted(IdGenerator.ulid(), name, amount))
            .with(accountingUser(actorId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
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
            .with(accountingUser(accountingId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.status").value("ISSUED"))
        .andReturn();
    return responseId(result);
  }

  private String responseId(MvcResult result) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get("id").asText();
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor accountingUser(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("ACCOUNTING"))))
        .authorities(new SimpleGrantedAuthority("ROLE_ACCOUNTING"));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor parentUser(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("PARENT"))))
        .authorities(new SimpleGrantedAuthority("ROLE_PARENT"));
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

    @Bean("taskExecutor")
    TaskExecutor taskExecutor() {
      return new SyncTaskExecutor();
    }
  }
}
