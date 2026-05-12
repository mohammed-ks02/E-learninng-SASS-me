package com.school.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.contracts.outbox.OutboxEvent;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

  @Mock
  private KafkaTemplate<String, String> kafkaTemplate;

  @Mock
  private OutboxEventRepository outboxEventRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void publishPendingEventsMarksEventPublished() throws Exception {
    OutboxEvent event = OutboxEvent.of("Tenant", "01ARZ3NDEKTSV4RRFFQ69G5F01", "TENANT_CREATED", """
        {"tenantId":"01ARZ3NDEKTSV4RRFFQ69G5FAV","eventType":"TENANT_CREATED"}
        """, "01ARZ3NDEKTSV4RRFFQ69G5FAV");
    when(outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxEvent.STATUS_PENDING))
        .thenReturn(List.of(event));
    when(kafkaTemplate.send(eq("tenant-events"), eq(event.getTenantId()), any()))
        .thenReturn(CompletableFuture.completedFuture(null));

    new OutboxPublisher(kafkaTemplate, outboxEventRepository, objectMapper).publishPendingEvents();

    assertThat(event.getStatus()).isEqualTo(OutboxEvent.STATUS_PUBLISHED);
    assertThat(event.getPublishedAt()).isNotNull();
    verify(outboxEventRepository).save(event);
  }

  @Test
  void publishPendingEventsMarksEventFailedWhenPayloadIsInvalidJson() {
    OutboxEvent event = OutboxEvent.of(
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5F02",
        "INVOICE_CREATED",
        "{invalid-json",
        "01ARZ3NDEKTSV4RRFFQ69G5FAV"
    );
    when(outboxEventRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxEvent.STATUS_PENDING))
        .thenReturn(List.of(event));

    new OutboxPublisher(kafkaTemplate, outboxEventRepository, objectMapper).publishPendingEvents();

    assertThat(event.getStatus()).isEqualTo(OutboxEvent.STATUS_FAILED);
    assertThat(event.getPublishedAt()).isNull();
    verify(kafkaTemplate, never()).send(any(), any(), any());
    verify(outboxEventRepository).save(event);
  }

  @Test
  void topicForMapsKnownAggregateTypes() {
    assertThat(OutboxPublisher.topicFor("Tenant")).isEqualTo("tenant-events");
    assertThat(OutboxPublisher.topicFor("Profile")).isEqualTo("people-events");
    assertThat(OutboxPublisher.topicFor("AttendanceSession")).isEqualTo("sis-events");
    assertThat(OutboxPublisher.topicFor("Grade")).isEqualTo("learning-events");
    assertThat(OutboxPublisher.topicFor("Payment")).isEqualTo("finance-events");
    assertThat(OutboxPublisher.topicFor("AuditLog")).isEqualTo("audit-events");
    assertThat(OutboxPublisher.topicFor("Conversation")).isEqualTo("misc-events");
  }
}
