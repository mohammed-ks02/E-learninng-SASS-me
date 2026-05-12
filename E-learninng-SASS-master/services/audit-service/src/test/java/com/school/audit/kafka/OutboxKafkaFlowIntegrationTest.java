package com.school.audit.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.audit.api.InternalAuditLogRequest;
import com.school.audit.service.AuditLogService;
import com.school.contracts.outbox.OutboxEvent;
import com.school.web.OutboxEventRepository;
import com.school.web.OutboxPublisher;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(OutboxKafkaFlowIntegrationTest.KafkaFlowTestConfiguration.class)
@EmbeddedKafka(partitions = 1, topics = "tenant-events")
@TestPropertySource(properties = "school.kafka.enabled=true")
class OutboxKafkaFlowIntegrationTest {
  @Autowired
  private KafkaTemplate<String, String> kafkaTemplate;

  @Autowired
  private AuditLogService auditLogService;

  @Autowired
  private ObjectMapper objectMapper;

  @Test
  void publishesOutboxEventToKafkaAndAuditConsumerRecordsIt() {
    OutboxEventRepository outboxRepository = mock(OutboxEventRepository.class);
    OutboxEvent event = OutboxEvent.of(
        "Tenant",
        "01ARZ3NDEKTSV4RRFFQ69G5F01",
        "TENANT_CREATED",
        """
        {
          "tenantId": "01ARZ3NDEKTSV4RRFFQ69G5FAV",
          "actorId": "school-admin-sub",
          "actorRole": "SUPER_ADMIN",
          "eventType": "TENANT_CREATED",
          "aggregateType": "Tenant",
          "aggregateId": "01ARZ3NDEKTSV4RRFFQ69G5F01",
          "before": null,
          "after": { "status": "ACTIVE" },
          "correlationId": "01ARZ3NDEKTSV4RRFFQ69G5FC1"
        }
        """,
        "01ARZ3NDEKTSV4RRFFQ69G5FAV"
    );
    when(outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxEvent.STATUS_PENDING))
        .thenReturn(List.of(event));

    new OutboxPublisher(kafkaTemplate, outboxRepository, objectMapper).publishPendingEvents();

    ArgumentCaptor<InternalAuditLogRequest> requestCaptor =
        ArgumentCaptor.forClass(InternalAuditLogRequest.class);
    verify(auditLogService, timeout(10_000)).record(requestCaptor.capture());
    verify(outboxRepository).save(event);

    InternalAuditLogRequest request = requestCaptor.getValue();
    assertThat(event.getStatus()).isEqualTo(OutboxEvent.STATUS_PUBLISHED);
    assertThat(request.tenantId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAV");
    assertThat(request.action()).isEqualTo("TENANT_CREATED");
    assertThat(request.entityType()).isEqualTo("Tenant");
    assertThat(request.entityId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5F01");
    assertThat(request.afterState()).isNotNull();
    assertThat(request.afterState().path("status").asText()).isEqualTo("ACTIVE");
    assertThat(request.correlationId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FC1");
    assertThat(request.serviceName()).isEqualTo("tenant-events");
  }

  @Configuration(proxyBeanMethods = false)
  @EnableKafka
  static class KafkaFlowTestConfiguration {

    @Bean
    ObjectMapper objectMapper() {
      return new ObjectMapper();
    }

    @Bean
    AuditLogService auditLogService() {
      AuditLogService auditLogService = mock(AuditLogService.class);
      when(auditLogService.record(any())).thenReturn(null);
      return auditLogService;
    }

    @Bean
    AuditEventConsumer auditEventConsumer(AuditLogService auditLogService, ObjectMapper objectMapper) {
      return new AuditEventConsumer(auditLogService, objectMapper);
    }

    @Bean
    ProducerFactory<String, String> producerFactory(EmbeddedKafkaBroker embeddedKafkaBroker) {
      Map<String, Object> properties = KafkaTestUtils.producerProps(embeddedKafkaBroker);
      properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
      properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
      return new DefaultKafkaProducerFactory<>(properties);
    }

    @Bean
    KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> producerFactory) {
      return new KafkaTemplate<>(producerFactory);
    }

    @Bean
    ConsumerFactory<String, String> consumerFactory(EmbeddedKafkaBroker embeddedKafkaBroker) {
      Map<String, Object> properties =
          KafkaTestUtils.consumerProps("audit-service-consumer", "false", embeddedKafkaBroker);
      properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
      properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
      properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
      return new DefaultKafkaConsumerFactory<>(properties);
    }

    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
        ConsumerFactory<String, String> consumerFactory
    ) {
      ConcurrentKafkaListenerContainerFactory<String, String> factory =
          new ConcurrentKafkaListenerContainerFactory<>();
      factory.setConsumerFactory(consumerFactory);
      return factory;
    }
  }
}
