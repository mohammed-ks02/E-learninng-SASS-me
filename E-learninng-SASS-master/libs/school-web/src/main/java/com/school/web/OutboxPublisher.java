package com.school.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.contracts.outbox.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

public class OutboxPublisher {
  private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);

  private final KafkaTemplate<String, String> kafkaTemplate;
  private final OutboxEventRepository outboxRepository;
  private final ObjectMapper objectMapper;

  public OutboxPublisher(
      KafkaTemplate<String, String> kafkaTemplate,
      OutboxEventRepository outboxRepository,
      ObjectMapper objectMapper
  ) {
    this.kafkaTemplate = kafkaTemplate;
    this.outboxRepository = outboxRepository;
    this.objectMapper = objectMapper;
  }

  @Scheduled(fixedDelay = 5000)
  @Transactional
  public void publishPendingEvents() {
    List<OutboxEvent> pending = outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxEvent.STATUS_PENDING);
    for (OutboxEvent event : pending) {
      try {
        String payload = objectMapper.readTree(event.getPayload()).toString();
        kafkaTemplate.send(topicFor(event.getAggregateType()), event.getTenantId(), payload)
            .get(5, TimeUnit.SECONDS);
        event.markPublished(Instant.now());
        outboxRepository.save(event);
      } catch (Exception ex) {
        event.markFailed();
        outboxRepository.save(event);
        LOG.error("Failed to publish outbox event {}", event.getId(), ex);
      }
    }
  }

  static String topicFor(String aggregateType) {
    return switch (aggregateType) {
      case "Tenant" -> "tenant-events";
      case "Profile", "TeacherAssignment", "ParentStudentLink" -> "people-events";
      case "Admission", "Student", "AttendanceSession", "AttendanceRecord" -> "sis-events";
      case "Assessment", "Grade", "ReportCard" -> "learning-events";
      case "Invoice", "Payment" -> "finance-events";
      case "AuditLog" -> "audit-events";
      default -> "misc-events";
    };
  }
}
