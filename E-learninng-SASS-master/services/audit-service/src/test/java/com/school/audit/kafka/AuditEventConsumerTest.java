package com.school.audit.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.audit.api.InternalAuditLogRequest;
import com.school.audit.service.AuditLogService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuditEventConsumerTest {

  @Mock
  private AuditLogService auditLogService;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void consumeMapsOutboxPayloadToAuditRequest() {
    AuditEventConsumer consumer = new AuditEventConsumer(auditLogService, objectMapper);
    ConsumerRecord<String, String> record = new ConsumerRecord<>(
        "tenant-events",
        0,
        0L,
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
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
        """
    );

    consumer.consume(record);

    ArgumentCaptor<InternalAuditLogRequest> captor = ArgumentCaptor.forClass(InternalAuditLogRequest.class);
    verify(auditLogService).record(captor.capture());
    InternalAuditLogRequest request = captor.getValue();
    assertThat(request.tenantId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAV");
    assertThat(request.actorId()).isEqualTo("school-admin-sub");
    assertThat(request.actorRole()).isEqualTo("SUPER_ADMIN");
    assertThat(request.action()).isEqualTo("TENANT_CREATED");
    assertThat(request.entityType()).isEqualTo("Tenant");
    assertThat(request.entityId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5F01");
    assertThat(request.beforeState()).isNull();
    assertThat(request.afterState()).isNotNull();
    assertThat(request.afterState().path("status").asText()).isEqualTo("ACTIVE");
    assertThat(request.correlationId()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FC1");
    assertThat(request.serviceName()).isEqualTo("tenant-events");
  }

  @Test
  void consumeSwallowsMalformedPayload() {
    AuditEventConsumer consumer = new AuditEventConsumer(auditLogService, objectMapper);
    ConsumerRecord<String, String> record = new ConsumerRecord<>("tenant-events", 0, 0L, "tenant", "{broken");

    consumer.consume(record);

    verify(auditLogService, never()).record(any());
  }
}
