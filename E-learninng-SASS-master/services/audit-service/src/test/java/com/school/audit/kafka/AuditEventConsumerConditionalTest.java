package com.school.audit.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.audit.service.AuditLogService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class AuditEventConsumerConditionalTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner().withUserConfiguration(AuditEventConsumerTestConfiguration.class);

  @Test
  void kafkaConsumerDisabledWhenKafkaToggleIsFalse() {
    contextRunner
        .withPropertyValues("school.kafka.enabled=false")
        .run(context -> assertThat(context).doesNotHaveBean(AuditEventConsumer.class));
  }

  @Test
  void kafkaConsumerEnabledWhenKafkaToggleIsTrue() {
    contextRunner
        .withPropertyValues("school.kafka.enabled=true")
        .run(context -> assertThat(context).hasSingleBean(AuditEventConsumer.class));
  }

  @Configuration(proxyBeanMethods = false)
  @Import(AuditEventConsumer.class)
  static class AuditEventConsumerTestConfiguration {

    @Bean
    AuditLogService auditLogService() {
      return mock(AuditLogService.class);
    }

    @Bean
    ObjectMapper objectMapper() {
      return new ObjectMapper();
    }
  }
}
