package com.school.sis;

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
import java.time.LocalDate;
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
class SisRbacSecurityTests {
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

  @MockBean
  private com.school.sis.service.CommNotificationClient commNotificationClient;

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
    Mockito.reset(commNotificationClient);
  }

  @Test
  void postAdmissionsWithTeacherReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(post("/admissions")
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
                """.formatted(IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid()))
            .with(user("teacher-sub", tenantId, "TEACHER")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void approveAdmissionWithParentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String admissionId = submitAdmission(tenantId, parentId);

    mockMvc.perform(post("/admissions/{id}/approve", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s"
                }
                """.formatted(IdGenerator.ulid()))
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void getAdmissionByDifferentParentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();
    String ownerParentId = IdGenerator.ulid();
    String otherParentId = IdGenerator.ulid();
    String admissionId = submitAdmission(tenantId, ownerParentId);

    mockMvc.perform(get("/admissions/{id}", admissionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(otherParentId, tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void getAttendanceSummaryForUnlinkedChildReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String ownerParentId = IdGenerator.ulid();
    String otherParentId = IdGenerator.ulid();
    String studentId = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, ownerParentId);

    mockMvc.perform(get("/attendance/students/{studentId}/summary", studentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(otherParentId, tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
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
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
  }

  private String seedStudent(String tenantId, String studentId, String classGroupId, String parentId) {
    String admissionId = IdGenerator.ulid();
    jdbcTemplate.update(
        """
            INSERT INTO admission_application (
              id, tenant_id, academic_year_id, level_id, student_first_name, student_last_name,
              student_birth_date, parent_id, status, submitted_at, created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'APPROVED', NOW(), NOW(), NOW())
            """,
        admissionId,
        tenantId,
        IdGenerator.ulid(),
        IdGenerator.ulid(),
        "Student",
        studentId.substring(0, 6),
        LocalDate.of(2018, 1, 1),
        parentId
    );
    jdbcTemplate.update(
        """
            INSERT INTO student (
              id, tenant_id, admission_id, first_name, last_name, birth_date,
              class_group_id, level_id, status, enrolled_at, created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', NOW(), NOW(), NOW())
            """,
        studentId,
        tenantId,
        admissionId,
        "Student",
        studentId.substring(0, 6),
        LocalDate.of(2018, 1, 1),
        classGroupId,
        IdGenerator.ulid()
    );
    return studentId;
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
