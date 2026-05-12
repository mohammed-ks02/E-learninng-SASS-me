package com.school.sis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import com.school.core.util.IdGenerator;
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
class AdmissionIntegrationTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("sis_db")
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
    jdbcTemplate.update("DELETE FROM attendance_record");
    jdbcTemplate.update("DELETE FROM attendance_session");
    jdbcTemplate.update("DELETE FROM admission_document");
    jdbcTemplate.update("DELETE FROM student");
    jdbcTemplate.update("DELETE FROM outbox_event");
    jdbcTemplate.update("DELETE FROM admission_application");
  }

  @Test
  void submitReviewApproveCreatesStudentAndOutbox() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String adminId = IdGenerator.ulid();

    MvcResult submitResult = mockMvc.perform(post("/admissions")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "parentId": "%s",
                  "academicYearId": "%s",
                  "levelId": "%s",
                  "studentFirstName": "Sara",
                  "studentLastName": "Student",
                  "studentBirthDate": "2018-05-12"
                }
                """.formatted(parentId, IdGenerator.ulid(), IdGenerator.ulid()))
            .with(parent(parentId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.status").value("SUBMITTED"))
        .andReturn();

    String admissionId = responseId(submitResult);

    mockMvc.perform(patch("/admissions/{id}/review", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(admin(adminId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
        .andExpect(header().exists(HeaderNames.CORRELATION_ID));

    MvcResult approveResult = mockMvc.perform(post("/admissions/{id}/approve", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s"
                }
                """.formatted(IdGenerator.ulid()))
            .with(admin(adminId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.admissionId").value(admissionId))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andReturn();

    String studentId = responseId(approveResult);

    Integer studentCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM student WHERE tenant_id = ? AND id = ? AND admission_id = ?",
        Integer.class,
        tenantId,
        studentId,
        admissionId
    );
    Integer submittedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'AdmissionSubmitted'",
        Integer.class,
        tenantId
    );
    Integer statusChangedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'AdmissionStatusChanged'",
        Integer.class,
        tenantId
    );
    Integer studentCreatedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'StudentCreated'",
        Integer.class,
        tenantId
    );
    String approvedPayload = jdbcTemplate.queryForObject(
        "SELECT payload FROM outbox_event WHERE tenant_id = ? AND event_type = 'ADMISSION_APPROVED'",
        String.class,
        tenantId
    );

    assertThat(studentCount).isEqualTo(1);
    assertThat(submittedCount).isEqualTo(1);
    assertThat(statusChangedCount).isEqualTo(2);
    assertThat(studentCreatedCount).isEqualTo(1);
    assertThat(approvedPayload).contains("\"status\":\"UNDER_REVIEW\"");
    assertThat(approvedPayload).contains("\"status\":\"APPROVED\"");
  }

  @Test
  void submitReviewRejectStoresReasonAndAudit() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String adminId = IdGenerator.ulid();
    String admissionId = submitAdmission(tenantId, parentId);

    mockMvc.perform(patch("/admissions/{id}/review", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(admin(adminId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

    mockMvc.perform(post("/admissions/{id}/reject", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "reason": "Missing mandatory documents"
                }
                """)
            .with(admin(adminId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.status").value("REJECTED"))
        .andExpect(jsonPath("$.rejectionReason").value("Missing mandatory documents"));

    String auditPayload = jdbcTemplate.queryForObject(
        "SELECT payload FROM outbox_event WHERE tenant_id = ? AND event_type = 'ADMISSION_REJECTED'",
        String.class,
        tenantId
    );
    String reason = jdbcTemplate.queryForObject(
        "SELECT rejection_reason FROM admission_application WHERE tenant_id = ? AND id = ?",
        String.class,
        tenantId,
        admissionId
    );

    assertThat(reason).isEqualTo("Missing mandatory documents");
    assertThat(auditPayload).contains("\"status\":\"UNDER_REVIEW\"");
    assertThat(auditPayload).contains("\"status\":\"REJECTED\"");
    assertThat(auditPayload).contains("\"rejectionReason\":\"Missing mandatory documents\"");
  }

  @Test
  void parentCannotReadAdmissionOfAnotherParent() throws Exception {
    String tenantId = IdGenerator.ulid();
    String ownerParentId = IdGenerator.ulid();
    String otherParentId = IdGenerator.ulid();
    String admissionId = submitAdmission(tenantId, ownerParentId);

    mockMvc.perform(get("/admissions/{id}", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parent(otherParentId, tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void approvedAdmissionCannotTransitionAgain() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String adminId = IdGenerator.ulid();
    String admissionId = submitAdmission(tenantId, parentId);

    mockMvc.perform(patch("/admissions/{id}/review", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(admin(adminId, tenantId)))
        .andExpect(status().isOk());

    mockMvc.perform(post("/admissions/{id}/approve", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("{}")
            .with(admin(adminId, tenantId)))
        .andExpect(status().isOk());

    mockMvc.perform(patch("/admissions/{id}/review", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(admin(adminId, tenantId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void admissionDocumentsEndpointReturnsPaginatedResponse() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String admissionId = submitAdmission(tenantId, parentId);

    mockMvc.perform(post("/admissions/{admissionId}/documents", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "documentType": "BIRTH_CERTIFICATE",
                  "mediaId": "%s"
                }
                """.formatted(IdGenerator.ulid()))
            .with(parent(parentId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID));

    mockMvc.perform(get("/admissions/{admissionId}/documents", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "1")
            .with(parent(parentId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  private String submitAdmission(String tenantId, String parentId) throws Exception {
    MvcResult result = mockMvc.perform(post("/admissions")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "parentId": "%s",
                  "academicYearId": "%s",
                  "levelId": "%s",
                  "studentFirstName": "Amine",
                  "studentLastName": "Applicant",
                  "studentBirthDate": "2017-09-01"
                }
                """.formatted(parentId, IdGenerator.ulid(), IdGenerator.ulid()))
            .with(parent(parentId, tenantId)))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
  }

  private String responseId(MvcResult result) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get("id").asText();
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor parent(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("PARENT"))))
        .authorities(new SimpleGrantedAuthority("ROLE_PARENT"));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor admin(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("SCHOOL_ADMIN"))))
        .authorities(new SimpleGrantedAuthority("ROLE_SCHOOL_ADMIN"));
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
