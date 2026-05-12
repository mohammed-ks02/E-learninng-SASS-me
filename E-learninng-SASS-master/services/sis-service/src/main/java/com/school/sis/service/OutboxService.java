package com.school.sis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.contracts.outbox.OutboxEvent;
import com.school.contracts.outbox.OutboxPayload;
import com.school.sis.repository.OutboxEventRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import com.school.web.RequestContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxService {
  private final OutboxEventRepository outboxEventRepository;
  private final ObjectMapper objectMapper;
  private final RequestAuditContext requestAuditContext;
  private final AuditClient auditClient;

  public OutboxService(
      OutboxEventRepository outboxEventRepository,
      ObjectMapper objectMapper,
      RequestAuditContext requestAuditContext,
      AuditClient auditClient
  ) {
    this.outboxEventRepository = outboxEventRepository;
    this.objectMapper = objectMapper;
    this.requestAuditContext = requestAuditContext;
    this.auditClient = auditClient;
  }

  public void append(
      String tenantId,
      String aggregateType,
      String aggregateId,
      String eventType,
      String correlationId,
      Object before,
      Object after
  ) {
    appendInternal(tenantId, aggregateType, aggregateId, eventType, correlationId, before, after);
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void appendInNewTransaction(
      String tenantId,
      String aggregateType,
      String aggregateId,
      String eventType,
      Object before,
      Object after
  ) {
    appendInternal(tenantId, aggregateType, aggregateId, eventType, requestAuditContext.correlationId(), before, after);
  }

  public void append(
      String tenantId,
      String aggregateType,
      String aggregateId,
      String eventType,
      Object before,
      Object after
  ) {
    appendInternal(tenantId, aggregateType, aggregateId, eventType, requestAuditContext.correlationId(), before, after);
  }

  private void appendInternal(
      String tenantId,
      String aggregateType,
      String aggregateId,
      String eventType,
      String correlationId,
      Object before,
      Object after
  ) {
    String resolvedCorrelationId = resolveCorrelationId(correlationId);
    OutboxPayload payload = OutboxPayload.of(
        eventType,
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        resolvedCorrelationId,
        aggregateType,
        aggregateId,
        before,
        after
    );

    outboxEventRepository.save(OutboxEvent.of(aggregateType, aggregateId, eventType, toJson(payload), tenantId));
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        eventType,
        aggregateType,
        aggregateId,
        before,
        after,
        resolvedCorrelationId,
        null
    ));
  }

  private String toJson(Object payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Unable to serialize outbox payload", ex);
    }
  }

  private String resolveCorrelationId(String correlationId) {
    String resolvedCorrelationId = RequestContext.normalize(correlationId);
    if (resolvedCorrelationId == null) {
      resolvedCorrelationId = RequestContext.normalize(requestAuditContext.correlationId());
    }
    if (resolvedCorrelationId == null) {
      throw new IllegalStateException("No correlationId in request context");
    }
    return resolvedCorrelationId;
  }
}
