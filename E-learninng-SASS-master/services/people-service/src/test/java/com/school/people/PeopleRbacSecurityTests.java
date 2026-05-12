package com.school.people;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class PeopleRbacSecurityTests {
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
  void postProfilesWithTeacherReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(post("/profiles")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "keycloakUserId": "teacher-sub",
                  "role": "TEACHER",
                  "firstName": "Alice",
                  "lastName": "Alpha",
                  "email": "alice@alpha.com"
                }
                """)
            .with(user("teacher-sub", tenantId, "TEACHER")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void getChildrenWithDifferentParentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();
    String ownerParentId = createProfile(
        tenantId,
        "owner-parent-sub",
        "PARENT",
        "Olivia",
        "Owner",
        "owner@alpha.com"
    );
    createProfile(
        tenantId,
        "other-parent-sub",
        "PARENT",
        "Peter",
        "Other",
        "other@alpha.com"
    );

    mockMvc.perform(get("/parents/{parentId}/children", ownerParentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("other-parent-sub", tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void deleteTeacherAssignmentWithAccountingReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(delete("/teachers/{teacherId}/assignments/{assignmentId}", IdGenerator.ulid(), IdGenerator.ulid())
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("accounting-sub", tenantId, "ACCOUNTING")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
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
            .with(user("school-admin-sub", tenantId, "SCHOOL_ADMIN")))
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
          .claim(JwtClaimNames.SUBJECT, "decoder")
          .claim(JwtClaimNames.TENANT_ID, IdGenerator.ulid())
          .build();
    }
  }
}
