package com.school.audit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.audit.api.AuditLogResponse;
import com.school.audit.api.InternalAuditLogRequest;
import com.school.audit.domain.AuditLog;
import com.school.audit.repository.AuditLogRepository;
import com.school.audit.repository.OutboxEventRepository;
import com.school.contracts.outbox.OutboxEvent;
import com.school.contracts.outbox.OutboxPayload;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {
  private final AuditLogRepository auditLogRepository;
  private final OutboxEventRepository outboxEventRepository;
  private final CurrentActorService currentActorService;
  private final ObjectMapper objectMapper;
  private final JdbcTemplate jdbcTemplate;

  public AuditLogService(
      AuditLogRepository auditLogRepository,
      OutboxEventRepository outboxEventRepository,
      CurrentActorService currentActorService,
      ObjectMapper objectMapper,
      JdbcTemplate jdbcTemplate
  ) {
    this.auditLogRepository = auditLogRepository;
    this.outboxEventRepository = outboxEventRepository;
    this.currentActorService = currentActorService;
    this.objectMapper = objectMapper;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Transactional
  public AuditLogResponse createInternal(InternalAuditLogRequest request, String ipAddress) {
    AuditLog auditLog = AuditLog.create(
        request.tenantId(),
        request.actorId(),
        request.actorRole(),
        request.action(),
        request.entityType(),
        request.entityId(),
        toJson(request.beforeState()),
        toJson(request.afterState()),
        request.correlationId(),
        ipAddress,
        request.serviceName()
    );
    if (insertIfAbsent(auditLog)) {
      appendOutboxEvent(auditLog);
      return toResponse(auditLog);
    }
    return auditLogRepository.findByDedupeKey(auditLog.getDedupeKey())
        .map(this::toResponse)
        .orElseThrow(() -> new IllegalStateException("Existing audit log not found after dedupe conflict"));
  }

  @Transactional
  public AuditLogResponse record(InternalAuditLogRequest request) {
    return createInternal(request, null);
  }

  @Transactional(readOnly = true)
  public PageResult<AuditLogResponse> search(
      String tenantId,
      String actorId,
      String action,
      String entityType,
      String entityId,
      String correlationId,
      Instant from,
      Instant to,
      int page,
      int size
  ) {
    Specification<AuditLog> specification = tenantScopeSpecification(tenantId)
        .and(equalsSpec("actorId", actorId))
        .and(equalsSpec("action", action))
        .and(equalsSpec("entityType", entityType))
        .and(equalsSpec("entityId", entityId))
        .and(equalsSpec("correlationId", correlationId))
        .and(from == null ? null : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("occurredAt"), from))
        .and(to == null ? null : (root, query, cb) -> cb.lessThanOrEqualTo(root.get("occurredAt"), to));

    return PageResult.from(
        auditLogRepository.findAll(
            specification,
            pageRequest(page, size, Sort.by(Sort.Direction.DESC, "occurredAt"))
        ),
        this::toResponse
    );
  }

  @Transactional(readOnly = true)
  public PageResult<AuditLogResponse> timelineByCorrelation(String correlationId, int page, int size) {
    Specification<AuditLog> specification = tenantScopeSpecification(null)
        .and(equalsSpec("correlationId", correlationId));
    return PageResult.from(
        auditLogRepository.findAll(
            specification,
            pageRequest(
                page,
                size,
                Sort.by(Sort.Direction.ASC, "occurredAt").and(Sort.by(Sort.Direction.ASC, "id"))
            )
        ),
        this::toResponse
    );
  }

  private Specification<AuditLog> tenantScopeSpecification(String requestedTenantId) {
    if (currentActorService.hasRole("SUPER_ADMIN")) {
      return equalsSpec("tenantId", requestedTenantId);
    }

    String currentTenant = currentActorService.tenantId();
    if (requestedTenantId != null && !requestedTenantId.equals(currentTenant)) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Cross-tenant access denied");
    }
    return equalsSpec("tenantId", currentTenant);
  }

  private Specification<AuditLog> equalsSpec(String field, String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return (root, query, cb) -> cb.equal(root.get(field), value.trim());
  }

  private PageRequest pageRequest(int page, int size, Sort sort) {
    if (page < 0) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "page must be >= 0",
          List.of(ValidationError.of("page", "page must be >= 0"))
      );
    }
    if (size <= 0) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "size must be greater than 0",
          List.of(ValidationError.of("size", "size must be greater than 0"))
      );
    }
    if (size > 100) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "Max page size is 100",
          List.of(ValidationError.of("size", "Max page size is 100"))
      );
    }
    return PageRequest.of(page, size, sort);
  }

  private AuditLogResponse toResponse(AuditLog auditLog) {
    return new AuditLogResponse(
        auditLog.getId(),
        auditLog.getTenantId(),
        auditLog.getActorId(),
        auditLog.getActorRole(),
        auditLog.getAction(),
        auditLog.getEntityType(),
        auditLog.getEntityId(),
        parseJson(auditLog.getBeforeState()),
        parseJson(auditLog.getAfterState()),
        auditLog.getCorrelationId(),
        auditLog.getIpAddress(),
        auditLog.getOccurredAt(),
        auditLog.getServiceName()
    );
  }

  private String toJson(JsonNode node) {
    if (node == null || node.isNull()) {
      return null;
    }
    try {
      return objectMapper.writeValueAsString(node);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Unable to serialize audit payload", ex);
    }
  }

  private String toJsonValue(Object value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Unable to serialize outbox payload", ex);
    }
  }

  private JsonNode parseJson(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return objectMapper.readTree(value);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Unable to parse audit payload", ex);
    }
  }

  private boolean insertIfAbsent(AuditLog auditLog) {
    return jdbcTemplate.update(
        """
            INSERT INTO audit_log (
              id,
              tenant_id,
              actor_id,
              actor_role,
              action,
              entity_type,
              entity_id,
              before_state,
              after_state,
              correlation_id,
              ip_address,
              occurred_at,
              service_name,
              dedupe_key
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT ON CONSTRAINT uq_audit_dedupe_key DO NOTHING
            """,
        auditLog.getId(),
        auditLog.getTenantId(),
        auditLog.getActorId(),
        auditLog.getActorRole(),
        auditLog.getAction(),
        auditLog.getEntityType(),
        auditLog.getEntityId(),
        auditLog.getBeforeState(),
        auditLog.getAfterState(),
        auditLog.getCorrelationId(),
        auditLog.getIpAddress(),
        Timestamp.from(auditLog.getOccurredAt()),
        auditLog.getServiceName(),
        auditLog.getDedupeKey()
    ) == 1;
  }

  private void appendOutboxEvent(AuditLog auditLog) {
    OutboxPayload payload = OutboxPayload.of(
        "AuditRecordCreated",
        auditLog.getTenantId(),
        auditLog.getActorId(),
        auditLog.getActorRole(),
        auditLog.getCorrelationId(),
        "AuditLog",
        auditLog.getId(),
        null,
        auditSnapshot(auditLog)
    );
    outboxEventRepository.save(
        OutboxEvent.of(
            "AuditLog",
            auditLog.getId(),
            "AuditRecordCreated",
            toJsonValue(payload),
            auditLog.getTenantId()
        )
    );
  }

  private Map<String, Object> auditSnapshot(AuditLog auditLog) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", auditLog.getId());
    snapshot.put("tenantId", auditLog.getTenantId());
    snapshot.put("actorId", auditLog.getActorId());
    snapshot.put("actorRole", auditLog.getActorRole());
    snapshot.put("action", auditLog.getAction());
    snapshot.put("entityType", auditLog.getEntityType());
    snapshot.put("entityId", auditLog.getEntityId());
    snapshot.put("beforeState", parseJson(auditLog.getBeforeState()));
    snapshot.put("afterState", parseJson(auditLog.getAfterState()));
    snapshot.put("correlationId", auditLog.getCorrelationId());
    snapshot.put("ipAddress", auditLog.getIpAddress());
    snapshot.put("occurredAt", auditLog.getOccurredAt());
    snapshot.put("serviceName", auditLog.getServiceName());
    snapshot.put("dedupeKey", auditLog.getDedupeKey());
    return snapshot;
  }
}
