package com.school.comm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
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
import java.net.URL;
import java.time.Instant;
import java.util.Base64;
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
import com.school.comm.service.PeopleDirectoryClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.core.sync.RequestBody;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CommServiceIntegrationTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("comm_db")
          .withUsername("school")
          .withPassword("test-postgres-password");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private ObjectMapper objectMapper;

  @MockBean
  private S3Presigner s3Presigner;

  @MockBean
  private S3Client s3Client;

  @MockBean
  private PeopleDirectoryClient peopleDirectoryClient;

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
  void cleanDatabase() throws Exception {
    jdbcTemplate.update("DELETE FROM message");
    jdbcTemplate.update("DELETE FROM conversation");
    jdbcTemplate.update("DELETE FROM notification_preference");
    jdbcTemplate.update("DELETE FROM outbox_event");
    jdbcTemplate.update("DELETE FROM notification");
    jdbcTemplate.update("DELETE FROM announcement");
    jdbcTemplate.update("DELETE FROM media_object");

    PresignedPutObjectRequest putRequest = Mockito.mock(PresignedPutObjectRequest.class);
    when(putRequest.url()).thenReturn(new URL("http://localhost:9000/upload"));
    when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putRequest);

    PresignedGetObjectRequest getRequest = Mockito.mock(PresignedGetObjectRequest.class);
    when(getRequest.url()).thenReturn(new URL("http://localhost:9000/download"));
    when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getRequest);

    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
        HeadObjectResponse.builder()
            .contentLength(1024L)
            .contentType("application/pdf")
            .build()
    );
    when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag").build());
    when(peopleDirectoryClient.hasActorRole(any(), any(), any(), any())).thenReturn(true);
  }

  @Test
  void presignUploadGeneratesUrlAndConfirmMarksMediaUploaded() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String actorId = "01ARZ3NDEKTSV4RRFFQ69G5FAW";

    MvcResult result = mockMvc.perform(post("/media/presign-upload")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "filename": "report.pdf",
                  "contentType": "application/pdf",
                  "sizeBytes": 1024
                }
                """)
            .with(user(actorId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.url").value("http://localhost:9000/upload"))
        .andReturn();

    String mediaId = responseId(result, "mediaId");

    mockMvc.perform(patch("/media/{id}/confirm", mediaId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(actorId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UPLOADED"));

    Integer count = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM media_object WHERE tenant_id = ? AND id = ? AND status = 'UPLOADED'",
        Integer.class,
        tenantId,
        mediaId
    );
    Integer requestedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'MEDIA_UPLOAD_REQUESTED'",
        Integer.class,
        tenantId,
        mediaId
    );
    Integer confirmedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'MEDIA_UPLOAD_CONFIRMED'",
        Integer.class,
        tenantId,
        mediaId
    );
    assertThat(count).isEqualTo(1);
    assertThat(requestedCount).isEqualTo(1);
    assertThat(confirmedCount).isEqualTo(1);
  }

  @Test
  void internalUploadBytesStoresUploadedMediaAndReturnsDownloadUrl() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String base64 = Base64.getEncoder().encodeToString("%PDF-internal".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    MvcResult result = mockMvc.perform(post("/internal/media/upload-bytes")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .header(HeaderNames.CORRELATION_ID, "01ARZ3NDEKTSV4RRFFQ69G5FC0")
            .with(internalServiceUser(tenantId))
            .content("""
                {
                  "filename": "receipt.pdf",
                  "contentType": "application/pdf",
                  "bytes": "%s",
                  "tenantId": "%s",
                  "uploadedBy": "01ARZ3NDEKTSV4RRFFQ69G5FB9"
                }
                """.formatted(base64, tenantId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mediaId").exists())
        .andExpect(jsonPath("$.presignedDownloadUrl").value("http://localhost:9000/download"))
        .andReturn();

    String mediaId = responseId(result, "mediaId");
    Integer uploadedCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM media_object WHERE tenant_id = ? AND id = ? AND status = 'UPLOADED'",
        Integer.class,
        tenantId,
        mediaId
    );
    Integer outboxCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'MEDIA_UPLOAD_INTERNAL'",
        Integer.class,
        tenantId,
        mediaId
    );
    assertThat(uploadedCount).isEqualTo(1);
    assertThat(outboxCount).isEqualTo(1);
  }

  @Test
  void notificationCreateAndReadFlowWorks() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String recipientId = "01ARZ3NDEKTSV4RRFFQ69G5FAX";
    String correlationId = "01ARZ3NDEKTSV4RRFFQ69G5FB0";

    MvcResult createResult = mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.CORRELATION_ID, correlationId)
            .with(internalServiceUser(tenantId))
            .content("""
                {
                  "tenantId": "%s",
                  "recipientId": "%s",
                  "type": "ATTENDANCE_ALERT",
                  "title": "Absence alert",
                  "body": "Threshold reached",
                  "entityType": "Student",
                  "entityId": "01ARZ3NDEKTSV4RRFFQ69G5FAY"
                }
                """.formatted(tenantId, recipientId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.recipientId").value(recipientId))
        .andReturn();

    String createdNotificationId = responseId(createResult, "id");
    Integer outboxCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'NOTIFICATION_CREATED'",
        Integer.class,
        tenantId,
        createdNotificationId
    );
    String payload = jdbcTemplate.queryForObject(
        "SELECT payload FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'NOTIFICATION_CREATED'",
        String.class,
        tenantId,
        createdNotificationId
    );
    assertThat(outboxCount).isEqualTo(1);
    assertThat(payload).contains(correlationId);

    MvcResult listResult = mockMvc.perform(get("/notifications")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(recipientId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].type").value("ATTENDANCE_ALERT"))
        .andReturn();

    String notificationId = objectMapper.readTree(listResult.getResponse().getContentAsString())
        .get("content").get(0).get("id").asText();

    mockMvc.perform(patch("/notifications/{id}/read", notificationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(recipientId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.readAt").exists());

    mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .with(internalServiceUser(tenantId))
            .content("""
                {
                  "tenantId": "%s",
                  "recipientId": "%s",
                  "type": "GENERAL",
                  "title": "Second notification"
                }
                """.formatted(tenantId, recipientId)))
        .andExpect(status().isOk());

    mockMvc.perform(patch("/notifications/read-all")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(recipientId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").value(1));
  }

  @Test
  void notificationCannotBeReadByAnotherRecipient() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String recipientId = "01ARZ3NDEKTSV4RRFFQ69G5FAX";
    String otherRecipientId = "01ARZ3NDEKTSV4RRFFQ69G5FB1";

    MvcResult createResult = mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .with(internalServiceUser(tenantId))
            .content("""
                {
                  "tenantId": "%s",
                  "recipientId": "%s",
                  "type": "GENERAL",
                  "title": "Private notification"
                }
                """.formatted(tenantId, recipientId)))
        .andExpect(status().isOk())
        .andReturn();

    String notificationId = responseId(createResult, "id");

    mockMvc.perform(patch("/notifications/{id}/read", notificationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(otherRecipientId, tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void parentTeacherConversationFlowCreatesNotificationsForBothSides() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String parentId = "01ARZ3NDEKTSV4RRFFQ69G5P01";
    String teacherId = "01ARZ3NDEKTSV4RRFFQ69G5T01";
    String studentId = "01ARZ3NDEKTSV4RRFFQ69G5S01";

    MvcResult conversationResult = createConversation(
        tenantId,
        parentId,
        "PARENT",
        teacherId,
        parentId,
        studentId,
        "Attendance follow-up"
    );
    String conversationId = responseId(conversationResult, "id");

    mockMvc.perform(post("/conversations/{conversationId}/messages", conversationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "body": "Hello teacher, can we discuss attendance?"
                }
                """)
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.senderRole").value("PARENT"));

    Integer teacherNotificationCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM notification WHERE tenant_id = ? AND recipient_id = ? AND type = 'MESSAGE_RECEIVED'",
        Integer.class,
        tenantId,
        teacherId
    );
    Integer messageSentCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_type = 'Message' AND event_type = 'MESSAGE_SENT'",
        Integer.class,
        tenantId
    );
    assertThat(teacherNotificationCount).isEqualTo(1);
    assertThat(messageSentCount).isEqualTo(1);

    mockMvc.perform(post("/conversations/{conversationId}/messages", conversationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "body": "Yes, I will send details this afternoon."
                }
                """)
            .with(user(teacherId, tenantId, "TEACHER")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.senderRole").value("TEACHER"));

    Integer parentNotificationCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM notification WHERE tenant_id = ? AND recipient_id = ? AND type = 'MESSAGE_RECEIVED'",
        Integer.class,
        tenantId,
        parentId
    );
    String lastMessageAt = jdbcTemplate.queryForObject(
        "SELECT last_message_at::text FROM conversation WHERE tenant_id = ? AND id = ?",
        String.class,
        tenantId,
        conversationId
    );
    assertThat(parentNotificationCount).isEqualTo(1);
    assertThat(lastMessageAt).isNotBlank();
  }

  @Test
  void parentCannotReadAnotherParentsConversation() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String ownerParentId = "01ARZ3NDEKTSV4RRFFQ69G5P11";
    String otherParentId = "01ARZ3NDEKTSV4RRFFQ69G5P12";
    String teacherId = "01ARZ3NDEKTSV4RRFFQ69G5T11";
    String studentId = "01ARZ3NDEKTSV4RRFFQ69G5S11";

    String conversationId = responseId(
        createConversation(tenantId, ownerParentId, "PARENT", teacherId, ownerParentId, studentId, "Private thread"),
        "id"
    );
    createMessage(tenantId, conversationId, ownerParentId, "PARENT", "Private message");

    mockMvc.perform(get("/conversations/{conversationId}/messages", conversationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(otherParentId, tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void listConversationsIsPaginatedForParent() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String parentId = "01ARZ3NDEKTSV4RRFFQ69G5P21";

    createConversation(
        tenantId,
        parentId,
        "PARENT",
        "01ARZ3NDEKTSV4RRFFQ69G5T21",
        parentId,
        "01ARZ3NDEKTSV4RRFFQ69G5S21",
        "Conversation one"
    );
    createConversation(
        tenantId,
        parentId,
        "PARENT",
        "01ARZ3NDEKTSV4RRFFQ69G5T22",
        parentId,
        "01ARZ3NDEKTSV4RRFFQ69G5S22",
        "Conversation two"
    );

    mockMvc.perform(get("/conversations")
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "1")
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2));
  }

  @Test
  void notificationPreferencesCanBeUpdatedByCurrentUser() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String parentId = "01ARZ3NDEKTSV4RRFFQ69G5P31";

    mockMvc.perform(put("/notifications/preferences")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                [
                  {
                    "eventType": "MESSAGE_RECEIVED",
                    "inApp": true,
                    "email": true,
                    "sms": false
                  }
                ]
                """)
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].eventType").value("MESSAGE_RECEIVED"))
        .andExpect(jsonPath("$[0].email").value(true));

    mockMvc.perform(get("/notifications/preferences")
            .header(HeaderNames.TENANT_ID, tenantId)
            .param("page", "0")
            .param("size", "10")
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].eventType").value("MESSAGE_RECEIVED"))
        .andExpect(jsonPath("$.content[0].inApp").value(true))
        .andExpect(jsonPath("$.content[0].email").value(true))
        .andExpect(jsonPath("$.content[0].sms").value(false))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(10))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @Test
  void announcementPublishCreatesOutboxAndIsVisibleToParent() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    String adminId = "01ARZ3NDEKTSV4RRFFQ69G5FB2";
    String parentId = "01ARZ3NDEKTSV4RRFFQ69G5FB3";

    MvcResult createResult = mockMvc.perform(post("/announcements")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "scope": "SCHOOL",
                  "title": "School open day",
                  "body": "Families are welcome on Friday."
                }
                """)
            .with(user(adminId, tenantId, "SCHOOL_ADMIN")))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.published").value(true))
        .andReturn();

    String announcementId = responseId(createResult, "id");
    Integer outboxCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM outbox_event WHERE tenant_id = ? AND aggregate_id = ? AND event_type = 'ANNOUNCEMENT_PUBLISHED'",
        Integer.class,
        tenantId,
        announcementId
    );
    assertThat(outboxCount).isEqualTo(1);

    mockMvc.perform(get("/announcements")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user(parentId, tenantId, "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(announcementId))
        .andExpect(jsonPath("$.content[0].scope").value("SCHOOL"));
  }

  @Test
  void parentCannotCreateAnnouncement() throws Exception {
    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";

    mockMvc.perform(post("/announcements")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "scope": "SCHOOL",
                  "title": "Forbidden",
                  "body": "Parent should not publish this."
                }
                """)
            .with(user("01ARZ3NDEKTSV4RRFFQ69G5FB4", tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void internalNotificationWithoutSecretIsForbidden() throws Exception {
    mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "tenantId": "01ARZ3NDEKTSV4RRFFQ69G5FAV",
                  "recipientId": "01ARZ3NDEKTSV4RRFFQ69G5FAX",
                  "type": "GENERAL",
                  "title": "Missing secret"
                }
                """))
        .andExpect(status().isUnauthorized())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.correlationId").exists());
  }

  private String responseId(MvcResult result, String field) throws Exception {
    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    return body.get(field).asText();
  }

  private MvcResult createConversation(
      String tenantId,
      String actorId,
      String role,
      String teacherId,
      String parentId,
      String studentId,
      String subject
  ) throws Exception {
    return mockMvc.perform(post("/conversations")
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "teacherId": "%s",
                  "parentId": "%s",
                  "studentId": "%s",
                  "subject": "%s"
                }
                """.formatted(teacherId, parentId, studentId, subject))
            .with(user(actorId, tenantId, role)))
        .andExpect(status().isCreated())
        .andReturn();
  }

  private void createMessage(
      String tenantId,
      String conversationId,
      String actorId,
      String role,
      String body
  ) throws Exception {
    mockMvc.perform(post("/conversations/{conversationId}/messages", conversationId)
            .header(HeaderNames.TENANT_ID, tenantId)
            .contentType(APPLICATION_JSON)
            .content("""
                {
                  "body": "%s"
                }
                """.formatted(body))
            .with(user(actorId, tenantId, role)))
        .andExpect(status().isCreated());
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
            .subject("service-account-sis-service")
            .claim("preferred_username", "service-account-sis-service")
            .claim("azp", "sis-service")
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
