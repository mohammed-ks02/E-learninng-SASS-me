package com.school.web.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.web.AuditClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SchoolWebAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(SchoolWebAutoConfiguration.class))
      .withBean(ObjectMapper.class, ObjectMapper::new)
      .withPropertyValues("spring.application.name=test-service");

  @Test
  void auditClientStartupFailsWhenEnabledAndInternalServiceAuthMissing() {
    contextRunner
        .withPropertyValues("school.audit.client.enabled=true")
        .run(context -> {
          assertThat(context).hasFailed();
          assertThat(context.getStartupFailure())
              .hasRootCauseInstanceOf(IllegalStateException.class)
              .hasMessageContaining("school.internal.service-auth.client-id, client-secret and issuer-uri/token-uri");
        });
  }

  @Test
  void auditClientStartsWhenEnabledAndInternalServiceAuthPresent() {
    contextRunner
        .withPropertyValues(
            "school.audit.client.enabled=true",
            "school.internal.service-auth.client-id=test-client",
            "school.internal.service-auth.client-secret=test-secret",
            "school.internal.service-auth.issuer-uri=http://localhost/test-realm"
        )
        .run(context -> assertThat(context).hasSingleBean(AuditClient.class));
  }

  @Test
  void auditClientStartsWhenDisabledAndInternalServiceAuthMissing() {
    contextRunner
        .withPropertyValues("school.audit.client.enabled=false")
        .run(context -> assertThat(context).hasSingleBean(AuditClient.class));
  }
}
