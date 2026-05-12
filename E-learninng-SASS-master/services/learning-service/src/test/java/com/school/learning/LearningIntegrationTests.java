package com.school.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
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
import com.school.learning.client.CommMediaClient;
import com.school.learning.client.PeopleServiceClient;
import com.school.web.AuditClient;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
class LearningIntegrationTests {

  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("learning_db")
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
  private PeopleServiceClient peopleServiceClient;

  @MockBean
  private CommMediaClient commMediaClient;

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
    jdbcTemplate.update("DELETE FROM grade");
    jdbcTemplate.update("DELETE FROM report_card");
    jdbcTemplate.update("DELETE FROM assessment");
    jdbcTemplate.update("DELETE FROM timetable_slot");
    jdbcTemplate.update("DELETE FROM outbox_event");
    reset(auditClient, peopleServiceClient, commMediaClient);
  }

  @Test
  void createAssessmentBulkGradeAndPublishPersistEverything() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String subjectId = IdGenerator.ulid();

    String assessmentId = createAssessment(tenantId, teacherId, academicYearId, classGroupId, subjectId);

    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 14.5, "comment": "Good" },
                    { "studentId": "%s", "score": 17.0, "comment": "Excellent" }
                  ]
                }
                """.formatted(IdGenerator.ulid(), IdGenerator.ulid()))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").exists())
        .andExpect(jsonPath("$[*].score", containsInAnyOrder(14.5, 17.0)))
        .andExpect(header().exists(HeaderNames.CORRELATION_ID));

    mockMvc.perform(post("/assessments/{id}/publish", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.published").value(true))
        .andExpect(header().exists(HeaderNames.CORRELATION_ID));

    Integer gradeCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM grade WHERE tenant_id = ? AND assessment_id = ?",
        Integer.class,
        tenantId,
        assessmentId
    );
    Boolean published = jdbcTemplate.queryForObject(
        "SELECT published FROM assessment WHERE tenant_id = ? AND id = ?",
        Boolean.class,
        tenantId,
        assessmentId
    );

    assertThat(gradeCount).isEqualTo(2);
    assertThat(published).isTrue();
  }

  @Test
  void timetableTeacherConflictReturns409() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(post("/timetable/slots")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content(slotPayload(IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid(),
                "MONDAY", LocalTime.of(8, 0), LocalTime.of(10, 0), "A-101"))
            .with(schoolAdmin("admin", tenantId)))
        .andExpect(status().isCreated());

    mockMvc.perform(post("/timetable/slots")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content(slotPayload(IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid(),
                "MONDAY", LocalTime.of(9, 0), LocalTime.of(11, 0), "B-202"))
            .with(schoolAdmin("admin", tenantId)))
        .andExpect(status().isCreated());

    String teacherId = IdGenerator.ulid();
    mockMvc.perform(post("/timetable/slots")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content(slotPayload(IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid(), teacherId,
                "TUESDAY", LocalTime.of(8, 0), LocalTime.of(10, 0), "C-303"))
            .with(schoolAdmin("admin", tenantId)))
        .andExpect(status().isCreated());

    mockMvc.perform(post("/timetable/slots")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content(slotPayload(IdGenerator.ulid(), IdGenerator.ulid(), IdGenerator.ulid(), teacherId,
                "TUESDAY", LocalTime.of(9, 30), LocalTime.of(11, 0), "D-404"))
            .with(schoolAdmin("admin", tenantId)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.message").value("Teacher conflict"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void generateReportCardCalculatesAverageAndUploadsReadablePdf() throws Exception {
    String tenantId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();
    seedPublishedAssessmentAndGrade(
        tenantId,
        academicYearId,
        IdGenerator.ulid(),
        studentId,
        new BigDecimal("14.00"),
        new BigDecimal("2.00")
    );
    seedPublishedAssessmentAndGrade(
        tenantId,
        academicYearId,
        IdGenerator.ulid(),
        studentId,
        new BigDecimal("18.00"),
        new BigDecimal("1.00")
    );
    seedPublishedAssessmentAndGrade(
        tenantId,
        IdGenerator.ulid(),
        IdGenerator.ulid(),
        studentId,
        new BigDecimal("2.00"),
        new BigDecimal("5.00")
    );

    ArgumentCaptor<byte[]> pdfCaptor = ArgumentCaptor.forClass(byte[].class);
    when(commMediaClient.uploadReportCardPdf(eq(tenantId), anyString(), pdfCaptor.capture(), anyString()))
        .thenReturn(IdGenerator.ulid());

    MvcResult result = mockMvc.perform(post("/report-cards/generate")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "studentId": "%s",
                  "academicYearId": "%s"
                }
                """.formatted(studentId, academicYearId))
            .with(schoolAdmin("school-admin", tenantId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.studentId").value(studentId))
        .andExpect(jsonPath("$.overallAverage").value(15.33))
        .andExpect(jsonPath("$.pdfMediaId").exists())
        .andReturn();

    String reportCardId = responseId(result);
    BigDecimal overallAverage = jdbcTemplate.queryForObject(
        "SELECT overall_average FROM report_card WHERE tenant_id = ? AND id = ?",
        BigDecimal.class,
        tenantId,
        reportCardId
    );

    assertThat(overallAverage.setScale(2, RoundingMode.HALF_UP)).isEqualByComparingTo("15.33");
    assertThat(pdfCaptor.getValue()).isNotEmpty();
    assertThat(new String(pdfCaptor.getValue(), 0, 4, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF");
  }

  @Test
  void parentCanReadLinkedChildReportCardPdf() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String reportCardId = seedReportCard(tenantId, studentId, IdGenerator.ulid(), IdGenerator.ulid());

    when(peopleServiceClient.isLinked(eq(tenantId), eq(parentId), eq(studentId), anyString())).thenReturn(true);
    when(commMediaClient.resolveDownloadUrl(eq(tenantId), anyString(), anyString()))
        .thenReturn(new CommMediaClient.DownloadUrl("media-1", "http://download/report-card.pdf", Instant.now().plusSeconds(600)));

    mockMvc.perform(get("/report-cards/{id}/pdf", reportCardId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parent(parentId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reportCardId").value(reportCardId))
        .andExpect(jsonPath("$.url").value("http://download/report-card.pdf"));
  }

  @Test
  void parentCannotReadUnlinkedChildReportCardPdf() throws Exception {
    String tenantId = IdGenerator.ulid();
    String parentId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();
    String reportCardId = seedReportCard(tenantId, studentId, IdGenerator.ulid(), IdGenerator.ulid());

    when(peopleServiceClient.isLinked(eq(tenantId), eq(parentId), eq(studentId), anyString())).thenReturn(false);

    mockMvc.perform(get("/report-cards/{id}/pdf", reportCardId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(parent(parentId, tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  @Test
  void upsertGradesOnDraftAssessmentUpdatesExistingGrade() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String subjectId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();

    String assessmentId = createAssessment(tenantId, teacherId, academicYearId, classGroupId, subjectId);
    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 12.00, "comment": "Initial" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk());

    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 16.50, "comment": "Updated while draft" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].studentId").value(studentId))
        .andExpect(jsonPath("$[0].score").value(16.5))
        .andExpect(jsonPath("$[0].comment").value("Updated while draft"));

    assertThat(fetchGradeScore(tenantId, assessmentId, studentId)).isEqualByComparingTo("16.50");
    assertThat(fetchGradeComment(tenantId, assessmentId, studentId)).isEqualTo("Updated while draft");
  }

  @Test
  void upsertGradesOnPublishedAssessmentRejectsModifiedGrade() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String subjectId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();

    String assessmentId = createAssessment(tenantId, teacherId, academicYearId, classGroupId, subjectId);
    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 12.00, "comment": "Initial" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk());

    mockMvc.perform(post("/assessments/{id}/publish", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk());

    reset(auditClient);

    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 16.50, "comment": "Updated after publish" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.message").value("Published grades are immutable. Open a correction request instead."))
        .andExpect(jsonPath("$.correlationId").exists());

    assertThat(fetchGradeScore(tenantId, assessmentId, studentId)).isEqualByComparingTo("12.00");
    assertThat(fetchGradeComment(tenantId, assessmentId, studentId)).isEqualTo("Initial");
    verifyNoInteractions(auditClient);
  }

  @Test
  void upsertGradesOnPublishedAssessmentAcceptsIdenticalGrade() throws Exception {
    String tenantId = IdGenerator.ulid();
    String teacherId = IdGenerator.ulid();
    String academicYearId = IdGenerator.ulid();
    String classGroupId = IdGenerator.ulid();
    String subjectId = IdGenerator.ulid();
    String studentId = IdGenerator.ulid();

    String assessmentId = createAssessment(tenantId, teacherId, academicYearId, classGroupId, subjectId);
    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 12.00, "comment": "Initial" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk());

    mockMvc.perform(post("/assessments/{id}/publish", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk());

    reset(auditClient);

    mockMvc.perform(post("/assessments/{id}/grades/bulk", assessmentId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "grades": [
                    { "studentId": "%s", "score": 12.00, "comment": "Initial" }
                  ]
                }
                """.formatted(studentId))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].studentId").value(studentId))
        .andExpect(jsonPath("$[0].score").value(12.0))
        .andExpect(jsonPath("$[0].comment").value("Initial"));

    assertThat(fetchGradeScore(tenantId, assessmentId, studentId)).isEqualByComparingTo("12.00");
    assertThat(fetchGradeComment(tenantId, assessmentId, studentId)).isEqualTo("Initial");
    verifyNoInteractions(auditClient);
  }

  private String createAssessment(
      String tenantId,
      String teacherId,
      String academicYearId,
      String classGroupId,
      String subjectId
  ) throws Exception {
    MvcResult result = mockMvc.perform(post("/assessments")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "classGroupId": "%s",
                  "academicYearId": "%s",
                  "subjectId": "%s",
                  "title": "Midterm",
                  "assessmentDate": "%s",
                  "maxScore": 20.00,
                  "coefficient": 2.00
                }
                """.formatted(classGroupId, academicYearId, subjectId, LocalDate.now()))
            .with(teacher(teacherId, tenantId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.academicYearId").value(academicYearId))
        .andReturn();
    return responseId(result);
  }

  private void seedPublishedAssessmentAndGrade(
      String tenantId,
      String academicYearId,
      String subjectId,
      String studentId,
      BigDecimal score,
      BigDecimal coefficient
  ) {
    String assessmentId = IdGenerator.ulid();
    jdbcTemplate.update(
        """
            INSERT INTO assessment (
              id, tenant_id, academic_year_id, class_group_id, subject_id, teacher_id, title, assessment_date,
              max_score, coefficient, published, published_at, created_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, true, NOW(), NOW())
            """,
        assessmentId,
        tenantId,
        academicYearId,
        IdGenerator.ulid(),
        subjectId,
        IdGenerator.ulid(),
        "Assessment " + subjectId.substring(0, 6),
        LocalDate.now(),
        new BigDecimal("20.00"),
        coefficient
    );
    jdbcTemplate.update(
        """
            INSERT INTO grade (
              id, tenant_id, assessment_id, student_id, score, comment, entered_by, entered_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
            """,
        IdGenerator.ulid(),
        tenantId,
        assessmentId,
        studentId,
        score,
        "Seeded",
        IdGenerator.ulid()
    );
  }

  private String seedReportCard(String tenantId, String studentId, String academicYearId, String mediaId) {
    String reportCardId = IdGenerator.ulid();
    jdbcTemplate.update(
        """
            INSERT INTO report_card (
              id, tenant_id, student_id, academic_year_id, overall_average, pdf_media_id,
              generated_at, published, created_at
            )
            VALUES (?, ?, ?, ?, ?, ?, NOW(), true, NOW())
            """,
        reportCardId,
        tenantId,
        studentId,
        academicYearId,
        new BigDecimal("15.00"),
        mediaId
    );
    return reportCardId;
  }

  private BigDecimal fetchGradeScore(String tenantId, String assessmentId, String studentId) {
    return jdbcTemplate.queryForObject(
        "SELECT score FROM grade WHERE tenant_id = ? AND assessment_id = ? AND student_id = ?",
        BigDecimal.class,
        tenantId,
        assessmentId,
        studentId
    );
  }

  private String fetchGradeComment(String tenantId, String assessmentId, String studentId) {
    return jdbcTemplate.queryForObject(
        "SELECT comment FROM grade WHERE tenant_id = ? AND assessment_id = ? AND student_id = ?",
        String.class,
        tenantId,
        assessmentId,
        studentId
    );
  }

  private String slotPayload(
      String academicYearId,
      String classGroupId,
      String subjectId,
      String teacherId,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String room
  ) {
    return """
        {
          "academicYearId": "%s",
          "classGroupId": "%s",
          "subjectId": "%s",
          "teacherId": "%s",
          "dayOfWeek": "%s",
          "startTime": "%s",
          "endTime": "%s",
          "room": "%s"
        }
        """.formatted(academicYearId, classGroupId, subjectId, teacherId, dayOfWeek, startTime, endTime, room);
  }

  private String responseId(MvcResult result) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get("id").asText();
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor teacher(String subject, String tenantId) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("TEACHER"))))
        .authorities(new SimpleGrantedAuthority("ROLE_TEACHER"));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor schoolAdmin(String subject, String tenantId) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, tenantId)
            .claim("realm_access", Map.of("roles", List.of("SCHOOL_ADMIN"))))
        .authorities(new SimpleGrantedAuthority("ROLE_SCHOOL_ADMIN"));
  }

  private static org.springframework.test.web.servlet.request.RequestPostProcessor parent(String subject, String tenantId) {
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
