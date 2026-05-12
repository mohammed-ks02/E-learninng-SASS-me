package com.school.sis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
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
class AttendanceIntegrationTests {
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
  void createSessionAndBulkMarkPersistRecords() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String studentOne = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-a");
    String studentTwo = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-b");

    String sessionId = createSession(tenantId, teacherId, classGroupId, LocalDate.now());

    mockMvc.perform(post("/attendance/sessions/{id}/records", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "records": [
                    { "studentId": "%s", "status": "PRESENT" },
                    { "studentId": "%s", "status": "LATE", "reason": "Bus delay" }
                  ]
                }
                """.formatted(studentOne, studentTwo))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$[0].studentId").value(studentOne))
        .andExpect(jsonPath("$[1].status").value("LATE"));

    Integer recordCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM attendance_record WHERE tenant_id = ? AND session_id = ?",
        Integer.class,
        tenantId,
        sessionId
    );
    Integer markedEventCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'AttendanceMarked'",
        Integer.class,
        tenantId
    );

    assertThat(recordCount).isEqualTo(2);
    assertThat(markedEventCount).isEqualTo(1);
  }

  @Test
  void sixAbsencesTriggerAttendanceAlertEvent() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String studentId = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-a");

    for (int i = 0; i < 6; i++) {
      String sessionId = createSession(tenantId, teacherId, classGroupId, LocalDate.now().minusDays(i));
      mockMvc.perform(post("/attendance/sessions/{id}/records", sessionId)
              .header(HeaderNames.TENANT_ID, tenantId)
              .contentType(APPLICATION_JSON)
              .content("""
                  {
                    "records": [
                      { "studentId": "%s", "status": "ABSENT", "reason": "Unexcused" }
                    ]
                  }
                  """.formatted(studentId))
              .with(teacher(teacherId, tenantId)))
          .andExpect(status().isOk());
    }

    Integer alertCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'AttendanceAlertTriggered'",
        Integer.class,
        tenantId
    );
    String alertPayload = jdbcTemplate.queryForObject(
        """
            SELECT payload
            FROM outbox_event
            WHERE tenant_id = ?
              AND event_type = 'AttendanceAlertTriggered'
            ORDER BY created_at DESC, id DESC
            LIMIT 1
            """,
        String.class,
        tenantId
    );

    assertThat(alertCount).isGreaterThanOrEqualTo(1);
    assertThat(alertPayload).contains("\"studentId\":\"" + studentId + "\"");
    assertThat(alertPayload).contains("\"threshold\":5");
    assertThat(alertPayload).contains("\"absenceCount\":6");
    verify(commNotificationClient, atLeastOnce()).sendAttendanceAlert(
        eq(tenantId),
        eq("parent-a"),
        eq(studentId),
        anyLong(),
        anyInt(),
        anyString()
    );
  }

  @Test
  void teacherCannotModifyAnotherTeachersSession() throws Exception {
    String tenantId = IdGenerator.ulid();
    String ownerTeacher = IdGenerator.ulid();
    String otherTeacher = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String studentId = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-a");
    String sessionId = createSession(tenantId, ownerTeacher, classGroupId, LocalDate.now());

    mockMvc.perform(post("/attendance/sessions/{id}/records", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "records": [
                    { "studentId": "%s", "status": "PRESENT" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(otherTeacher, tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void closedSessionCannotBeModifiedAndAttemptIsAudited() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String studentId = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-a");
    String sessionId = createSession(tenantId, teacherId, classGroupId, LocalDate.now());

    mockMvc.perform(patch("/attendance/sessions/{id}/close", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CLOSED"))
        .andExpect(header().exists(HeaderNames.CORRELATION_ID));

    mockMvc.perform(post("/attendance/sessions/{id}/records", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "records": [
                    { "studentId": "%s", "status": "ABSENT" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.correlationId").exists());

    Integer editedAfterCloseCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'ATTENDANCE_EDITED_AFTER_CLOSE'",
        Integer.class,
        tenantId
    );
    assertThat(editedAfterCloseCount).isEqualTo(1);
  }

  @Test
  void parentCannotReadSummaryOfUnlinkedChild() throws Exception {
    String tenantId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String ownerParent = IdGenerator.ulid();
    String otherParent = IdGenerator.ulid();
    String studentId = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, ownerParent);

    mockMvc.perform(get("/attendance/students/{studentId}/summary", studentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parent(otherParent, tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void sessionRecordsEndpointIsPaginated() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String studentOne = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-a");
    String studentTwo = seedStudent(tenantId, IdGenerator.ulid(), classGroupId, "parent-b");
    String sessionId = createSession(tenantId, teacherId, classGroupId, LocalDate.now());

    mockMvc.perform(post("/attendance/sessions/{id}/records", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "records": [
                    { "studentId": "%s", "status": "PRESENT" },
                    { "studentId": "%s", "status": "ABSENT" }
                  ]
                }
                """.formatted(studentOne, studentTwo))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk());

    String firstPage = mockMvc.perform(get("/attendance/sessions/{id}/records", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("page", "0")
            .queryParam("size", "1")
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andReturn()
        .getResponse()
        .getContentAsString();

    String secondPage = mockMvc.perform(get("/attendance/sessions/{id}/records", sessionId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .queryParam("page", "1")
            .queryParam("size", "1")
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andReturn()
        .getResponse()
        .getContentAsString();

    java.util.Set<String> studentIds = java.util.Set.of(
        objectMapper.readTree(firstPage).get("content").get(0).get("studentId").asText(),
        objectMapper.readTree(secondPage).get("content").get(0).get("studentId").asText()
    );
    assertThat(studentIds).containsExactlyInAnyOrder(studentOne, studentTwo);
  }

  private String createSession(String tenantId, String teacherId, String classGroupId, LocalDate date) throws Exception {
    MvcResult result = mockMvc.perform(post("/attendance/sessions")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s",
                  "sessionDate": "%s"
                }
                """.formatted(classGroupId, date))
            .with(teacher(teacherId, tenantId)))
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

  private static org.springframework.test.web.servlet.request.RequestPostProcessor teacher(
      String subject,
      String tenantId
  ) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("TEACHER"))))
        .authorities(new SimpleGrantedAuthority("ROLE_TEACHER"));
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
