package com.school.people;

import static org.assertj.core.api.Assertions.assertThat;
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
class PeopleIntegrationTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("people_db")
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
    jdbcTemplate.update("DELETE FROM teacher_assignment");
    jdbcTemplate.update("DELETE FROM parent_student_link");
    jdbcTemplate.update("DELETE FROM outbox_event");
    jdbcTemplate.update("DELETE FROM profile");
  }

  @Test
  void createProfilePersistsDataUpdateCreatesAuditAndCrossTenantReadFails() throws Exception {
    String alphaTenantId = IdGenerator.ulid();
    String betaTenantId = IdGenerator.ulid();

    MvcResult createResult = mockMvc.perform(post("/profiles")
            .header(HeaderNames.TENANT_ID, alphaTenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "keycloakUserId": "teacher-alpha-sub",
                  "role": "TEACHER",
                  "firstName": "Alice",
                  "lastName": "Alpha",
                  "email": "alice@alpha.com",
                  "phone": "+212600000001"
                }
                """)
            .with(schoolAdmin("alpha-admin-sub", alphaTenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.tenantId").value(alphaTenantId))
        .andReturn();

    String profileId = responseId(createResult);

    Integer profileCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM profile WHERE tenant_id = ? AND id = ?",
        Integer.class,
        alphaTenantId,
        profileId
    );
    assertThat(profileCount).isEqualTo(1);

    mockMvc.perform(put("/profiles/{id}", profileId)
            .header(HeaderNames.TENANT_ID, alphaTenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "firstName": "Alicia",
                  "lastName": "Alpha",
                  "email": "alicia@alpha.com",
                  "phone": "+212600000009",
                  "status": "ACTIVE"
                }
                """)
            .with(schoolAdmin("alpha-admin-sub", alphaTenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.firstName").value("Alicia"))
        .andExpect(jsonPath("$.email").value("alicia@alpha.com"));

    Integer updatedEventCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'PROFILE_UPDATED'",
        Integer.class,
        alphaTenantId
    );
    String updatedPayload = jdbcTemplate.queryForObject(
        "SELECT payload FROM outbox_event WHERE tenant_id = ? AND event_type = 'PROFILE_UPDATED'",
        String.class,
        alphaTenantId
    );
    assertThat(updatedEventCount).isEqualTo(1);
    assertThat(updatedPayload).contains("\"actorId\":\"alpha-admin-sub\"");
    assertThat(updatedPayload).contains("\"firstName\":\"Alice\"");
    assertThat(updatedPayload).contains("\"firstName\":\"Alicia\"");

    mockMvc.perform(get("/profiles/{id}", profileId)
            .header(HeaderNames.TENANT_ID, betaTenantId)
            .with(schoolAdmin("beta-admin-sub", betaTenantId)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void createProfileRejectsInvalidEmail() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(post("/profiles")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "keycloakUserId": "teacher-alpha-sub",
                  "role": "TEACHER",
                  "firstName": "Alice",
                  "lastName": "Alpha",
                  "email": "not-an-email"
                }
                """)
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.validationErrors[0].field").value("email"))
        .andExpect(jsonPath("$.validationErrors[0].message").value("email must be a well-formed email address"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void linkParentStudentRejectsDuplicateAndCreatesAudit() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = createProfile(tenantId, "parent-sub", "PARENT", "Paula", "Parent", "parent@alpha.com");
    String studentId = createProfile(tenantId, "student-sub", "STUDENT", "Sam", "Student", "student@alpha.com");

    mockMvc.perform(post("/parents/{parentId}/children/{studentId}", parentId, studentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "relationship": "MOTHER"
                }
                """)
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.parentId").value(parentId))
        .andExpect(jsonPath("$.studentId").value(studentId));

    mockMvc.perform(post("/parents/{parentId}/children/{studentId}", parentId, studentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "relationship": "MOTHER"
                }
                """)
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.correlationId").exists());

    Integer linkCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM parent_student_link WHERE tenant_id = ? AND parent_id = ? AND student_id = ?",
        Integer.class,
        tenantId,
        parentId,
        studentId
    );
    Integer outboxCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'PARENT_LINKED_TO_STUDENT'",
        Integer.class,
        tenantId
    );
    assertThat(linkCount).isEqualTo(1);
    assertThat(outboxCount).isEqualTo(1);
  }

  @Test
  void parentCannotAccessUnlinkedChild() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = createProfile(tenantId, "parent-sub", "PARENT", "Paula", "Parent", "parent@alpha.com");
    String linkedStudentId = createProfile(tenantId, "linked-student-sub", "STUDENT", "Lina", "Linked", "linked@alpha.com");
    String otherStudentId = createProfile(tenantId, "other-student-sub", "STUDENT", "Omar", "Other", "other@alpha.com");

    linkParentAndStudent(tenantId, parentId, linkedStudentId);

    mockMvc.perform(get("/profiles/{id}", linkedStudentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parentUser("parent-sub", tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.id").value(linkedStudentId));

    mockMvc.perform(get("/profiles/{id}", otherStudentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parentUser("parent-sub", tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void assignTeacherRejectsDuplicateAndCreatesAudit() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = createProfile(
        tenantId,
        "teacher-sub",
        "TEACHER",
        "Theo",
        "Teacher",
        "teacher@alpha.com"
    );
    String classGroupId = IdGenerator.ulid();
    String subjectId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();

    mockMvc.perform(post("/teachers/{teacherId}/assignments", teacherId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s",
                  "subjectId": "%s",
                  "academicYearId": "%s"
                }
                """.formatted(classGroupId, subjectId, academicYearId))
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isCreated())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.teacherId").value(teacherId));

    mockMvc.perform(post("/teachers/{teacherId}/assignments", teacherId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s",
                  "subjectId": "%s",
                  "academicYearId": "%s"
                }
                """.formatted(classGroupId, subjectId, academicYearId))
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.correlationId").exists());

    Integer assignmentCount = jdbcTemplate.queryForObject(
        """
            SELECT COUNT(*)
            FROM teacher_assignment
            WHERE tenant_id = ?
              AND teacher_id = ?
              AND class_group_id = ?
              AND subject_id = ?
              AND academic_year_id = ?
            """,
        Integer.class,
        tenantId,
        teacherId,
        classGroupId,
        subjectId,
        academicYearId
    );
    Integer outboxCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND event_type = 'TEACHER_ASSIGNED'",
        Integer.class,
        tenantId
    );
    assertThat(assignmentCount).isEqualTo(1);
    assertThat(outboxCount).isEqualTo(1);
  }

  @Test
  void listEndpointsReturnPaginatedResponses() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = createProfile(tenantId, "teacher-sub", "TEACHER", "Theo", "Teacher", "teacher@alpha.com");
    String parentId = createProfile(tenantId, "parent-sub", "PARENT", "Paula", "Parent", "parent@alpha.com");
    String studentId = createProfile(tenantId, "student-sub", "STUDENT", "Sam", "Student", "student@alpha.com");
    String classGroupId = IdGenerator.ulid();
    String subjectId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();

    linkParentAndStudent(tenantId, parentId, studentId);

    mockMvc.perform(post("/teachers/{teacherId}/assignments", teacherId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s",
                  "subjectId": "%s",
                  "academicYearId": "%s"
                }
                """.formatted(classGroupId, subjectId, academicYearId))
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isCreated());

    mockMvc.perform(get("/profiles")
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "2")
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(2))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(2));

    mockMvc.perform(get("/parents/{parentId}/children", parentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "1")
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(studentId))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1));

    mockMvc.perform(get("/teachers/{teacherId}/assignments", teacherId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "1")
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].teacherId").value(teacherId))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  private String createProfile(
      String tenantId,
      String keycloakUserId,
      String role,
      String firstName,
      String lastName,
      String email
  ) throws Exception {
    MvcResult result = mockMvc.perform(post("/profiles")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "keycloakUserId": "%s",
                  "role": "%s",
                  "firstName": "%s",
                  "lastName": "%s",
                  "email": "%s"
                }
                """.formatted(keycloakUserId, role, firstName, lastName, email))
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isCreated())
        .andReturn();
    return responseId(result);
  }

  private void linkParentAndStudent(String tenantId, String parentId, String studentId) throws Exception {
    mockMvc.perform(post("/parents/{parentId}/children/{studentId}", parentId, studentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "relationship": "LEGAL_GUARDIAN"
                }
                """)
            .with(schoolAdmin("alpha-admin-sub", tenantId)))
        .andExpect(status().isCreated());
  }

  private String responseId(MvcResult result) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get("id").asText();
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
          .claim(JwtClaimNames.SUBJECT, "decoder")
          .claim(JwtClaimNames.TENANT_ID, IdGenerator.ulid())
          .build();
    }
  }
}
