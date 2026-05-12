package com.school.audit;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import com.school.core.util.IdGenerator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuditRbacSecurityTests {
  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("audit_db")
          .withUsername("school")
          .withPassword("test-postgres-password");

  @Autowired
  private MockMvc mockMvc;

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

  @Test
  void getAuditLogsWithStudentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(get("/audit-logs")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("student-sub", tenantId, "STUDENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void getAuditLogsWithParentReturnsForbidden() throws Exception {
    String tenantId = IdGenerator.ulid();

    mockMvc.perform(get("/audit-logs")
            .header(HeaderNames.TENANT_ID, tenantId)
            .with(user("parent-sub", tenantId, "PARENT")))
        .andExpect(status().isForbidden())
        .andExpect(header().exists(HeaderNames.CORRELATION_ID))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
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
