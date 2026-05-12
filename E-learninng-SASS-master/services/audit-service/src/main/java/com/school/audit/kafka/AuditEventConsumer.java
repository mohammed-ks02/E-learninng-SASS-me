package com.school.audit.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.audit.api.InternalAuditLogRequest;
import com.school.audit.service.AuditLogService;
import com.school.core.util.IdGenerator;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "school.kafka.enabled", havingValue = "true")
public class AuditEventConsumer {
  private static final Logger LOG = LoggerFactory.getLogger(AuditEventConsumer.class);

  private final AuditLogService auditLogService;
  private final ObjectMapper objectMapper;

  public AuditEventConsumer(AuditLogService auditLogService, ObjectMapper objectMapper) {
    this.auditLogService = auditLogService;
    this.objectMapper = objectMapper;
  }

  @KafkaListener(
      topics = {
          "tenant-events",
          "people-events",
          "sis-events",
          "learning-events",
          "finance-events",
          "misc-events"
      },
      groupId = "audit-service-consumer"
  )
  public void consume(ConsumerRecord<String, String> record) {
    try {
      JsonNode payload = objectMapper.readTree(record.value());
      auditLogService.record(new InternalAuditLogRequest(
          textOrNull(payload, "tenantId"),
          payload.path("actorId").asText("system"),
          textOrNull(payload, "actorRole"),
          payload.path("eventType").asText("UNKNOWN"),
          payload.path("aggregateType").asText("UNKNOWN"),
          textOrNull(payload, "aggregateId"),
          jsonOrNull(payload.get("before")),
          jsonOrNull(payload.get("after")),
          payload.path("correlationId").asText(IdGenerator.ulid()),
          record.topic()
      ));
    } catch (Exception ex) {
      LOG.error("Failed to process audit event from topic {}", record.topic(), ex);
    }
  }

  private static String textOrNull(JsonNode payload, String fieldName) {
    if (payload == null) {
      return null;
    }
    String value = payload.path(fieldName).asText(null);
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private static JsonNode jsonOrNull(JsonNode node) {
    if (node == null || node.isMissingNode() || node.isNull()) {
      return null;
    }
    return node;
  }
}
