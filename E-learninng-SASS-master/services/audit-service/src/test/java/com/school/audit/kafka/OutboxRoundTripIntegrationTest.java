package com.school.audit.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.contracts.outbox.OutboxEvent;
import com.school.contracts.outbox.OutboxPayload;
import com.school.web.OutboxEventRepository;
import com.school.web.OutboxPublisher;
import com.school.audit.service.AuditLogService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@EmbeddedKafka(partitions = 1, topics = {"tenant-events"})
@TestPropertySource(properties = {
    "school.kafka.enabled=true",
    "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}"
})
class OutboxRoundTripIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRESQL =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("audit_db")
          .withUsername("school")
          .withPassword("test-postgres-password");

  @DynamicPropertySource
  static void overrideDatasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRESQL::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRESQL::getUsername);
    registry.add("spring.datasource.password", POSTGRESQL::getPassword);
    registry.add("spring.flyway.url", POSTGRESQL::getJdbcUrl);
    registry.add("spring.flyway.user", POSTGRESQL::getUsername);
    registry.add("spring.flyway.password", POSTGRESQL::getPassword);
  }

  @Autowired
  private OutboxEventRepository outboxEventRepository;

  @Autowired
  private OutboxPublisher outboxPublisher;

  @Autowired
  private ObjectMapper objectMapper;

  @MockBean
  private AuditLogService auditLogService;

  @Test
  void publishesOutboxRowAndConsumerProcessesIt() throws Exception {
    outboxEventRepository.deleteAll();

    String tenantId = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    OutboxPayload payload = OutboxPayload.of(
        "TENANT_CREATED",
        tenantId,
        "system",
        "SYSTEM",
        "corr-1",
        "Tenant",
        "agg-1",
        null,
        Map.of("status", "ACTIVE")
    );

    OutboxEvent event = OutboxEvent.of(
        "Tenant",
        "agg-1",
        "TENANT_CREATED",
        objectMapper.writeValueAsString(payload),
        tenantId
    );

    outboxEventRepository.save(event);

    // publish pending events (synchronous send + consumer will process)
    outboxPublisher.publishPendingEvents();

    OutboxEvent reloaded = outboxEventRepository.findById(event.getId()).orElseThrow();
    assertThat(reloaded.getStatus()).isEqualTo(OutboxEvent.STATUS_PUBLISHED);

    // consumer should have invoked auditLogService.record() exactly once
    verify(auditLogService, timeout(10_000).times(1)).record(any());

    // publishing again should not cause duplicate processing
    outboxPublisher.publishPendingEvents();
    verify(auditLogService, timeout(1_000).times(1)).record(any());
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class TestCfg {
    // Intentionally empty - rely on Spring Boot autoconfig for Kafka and datasources
  }
}
