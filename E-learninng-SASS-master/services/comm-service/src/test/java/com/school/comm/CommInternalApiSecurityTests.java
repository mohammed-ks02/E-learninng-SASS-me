package com.school.comm;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.school.comm.service.PeopleDirectoryClient;
import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import java.net.URL;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CommInternalApiSecurityTests {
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

    PresignedGetObjectRequest getRequest = Mockito.mock(PresignedGetObjectRequest.class);
    when(getRequest.url()).thenReturn(new URL("http://localhost:9000/download"));
    when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getRequest);
    when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenReturn(PutObjectResponse.builder().eTag("etag").build());
  }

  @Test
  void internalMediaWithoutAuthReturnsUnauthorized() throws Exception {
    mockMvc.perform(post("/internal/media/upload-bytes")
            .contentType(APPLICATION_JSON)
            .content(validPayload("tenant-alpha")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  void internalMediaWithSchoolAdminReturnsForbidden() throws Exception {
    String tenantId = "tenant-alpha";

    mockMvc.perform(post("/internal/media/upload-bytes")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN"))
            .content(validPayload(tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void internalMediaWithForgedTenantReturnsForbidden() throws Exception {
    mockMvc.perform(post("/internal/media/upload-bytes")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, "tenant-alpha")
            .with(internalServiceUser("tenant-alpha"))
            .content(validPayload("tenant-beta")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
  }

  @Test
  void internalMediaWithLegitimateInternalServiceReturnsUploadedMedia() throws Exception {
    String tenantId = "tenant-alpha";

    mockMvc.perform(post("/internal/media/upload-bytes")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(internalServiceUser(tenantId))
            .content(validPayload(tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.mediaId").exists())
        .andExpect(jsonPath("$.presignedDownloadUrl").value("http://localhost:9000/download"));
  }

  @Test
  void internalNotificationWithoutAuthReturnsUnauthorized() throws Exception {
    mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .content(validNotificationPayload("tenant-alpha")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  void internalNotificationWithSchoolAdminReturnsForbidden() throws Exception {
    String tenantId = "tenant-alpha";

    mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("school-admin", tenantId, "SCHOOL_ADMIN"))
            .content(validNotificationPayload(tenantId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void internalNotificationWithForgedTenantReturnsForbidden() throws Exception {
    mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, "tenant-alpha")
            .with(internalServiceUser("tenant-alpha"))
            .content(validNotificationPayload("tenant-beta")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
  }

  @Test
  void internalNotificationWithLegitimateInternalServiceReturnsCreatedNotification() throws Exception {
    String tenantId = "tenant-alpha";

    mockMvc.perform(post("/internal/notifications")
            .contentType(APPLICATION_JSON)
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(internalServiceUser(tenantId))
            .content(validNotificationPayload(tenantId)))
        .andExpect(status().isOk())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.tenantId").value(tenantId))
        .andExpect(jsonPath("$.type").value("GENERAL"));
  }

  private String validPayload(String tenantId) {
    String base64 = Base64.getEncoder().encodeToString("%PDF-secure".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    return """
        {
          "filename": "receipt.pdf",
          "contentType": "application/pdf",
          "bytes": "%s",
          "tenantId": "%s",
          "uploadedBy": "actor-1"
        }
        """.formatted(base64, tenantId);
  }

  private String validNotificationPayload(String tenantId) {
    return """
        {
          "tenantId": "%s",
          "recipientId": "parent-1",
          "type": "GENERAL",
          "title": "Notification title",
          "body": "Notification body",
          "entityType": "Student",
          "entityId": "student-1"
        }
        """.formatted(tenantId);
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
          .claim(JwtClaimNames.TENANT_ID, "tenant-alpha")
          .build();
    }
  }
}
