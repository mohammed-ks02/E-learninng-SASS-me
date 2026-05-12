package com.school.finance.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.finance.api.CreateFeePlanRequest;
import com.school.finance.api.FeePlanResponse;
import com.school.finance.domain.FeePlan;
import com.school.finance.repository.FeePlanRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeePlanService {
  private final FeePlanRepository feePlanRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;
  private final AuditClient auditClient;
  private final RequestAuditContext requestAuditContext;

  public FeePlanService(
      FeePlanRepository feePlanRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService,
      AuditClient auditClient,
      RequestAuditContext requestAuditContext
  ) {
    this.feePlanRepository = feePlanRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public FeePlanResponse createFeePlan(CreateFeePlanRequest request) {
    String tenantId = currentActorService.tenantId();
    FeePlan feePlan = feePlanRepository.save(
        FeePlan.create(
            tenantId,
            request.academicYearId(),
            request.name(),
            request.description(),
            request.amount(),
            request.currency(),
            request.applicableTo(),
            request.dueDate()
        )
    );

    Map<String, Object> after = snapshot(feePlan);
    outboxService.append(tenantId, "FeePlan", feePlan.getId(), "FeePlanCreated", null, after);
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "FEE_PLAN_CREATED",
        "FeePlan",
        feePlan.getId(),
        null,
        after,
        requestAuditContext.correlationId(),
        null
    ));

    return FeePlanResponse.from(feePlan);
  }

  @Transactional(readOnly = true)
  public PageResult<FeePlanResponse> listFeePlans(String academicYearId, int page, int size) {
    String tenantId = currentActorService.tenantId();
    if (academicYearId == null || academicYearId.isBlank()) {
      return PageResult.from(
          feePlanRepository.findAllByTenantId(
              tenantId,
              pageRequest(page, size)
          ),
          FeePlanResponse::from
      );
    }
    return PageResult.from(
        feePlanRepository.findAllByTenantIdAndAcademicYearId(
            tenantId,
            academicYearId.trim(),
            pageRequest(page, size)
        ),
        FeePlanResponse::from
    );
  }

  @Transactional(readOnly = true)
  public FeePlanResponse getFeePlan(String id) {
    return FeePlanResponse.from(requireFeePlan(id));
  }

  @Transactional(readOnly = true)
  public FeePlan requireFeePlan(String id) {
    return feePlanRepository.findByTenantIdAndId(currentActorService.tenantId(), normalizeId(id, "id"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Fee plan not found"));
  }

  private String normalizeId(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw validationError(field, field + " is required");
    }
    return value.trim();
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }

  private PageRequest pageRequest(int page, int size) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0) {
      throw validationError("size", "size must be greater than 0");
    }
    if (size > 100) {
      throw validationError("size", "Max page size is 100");
    }
    return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
  }

  private Map<String, Object> snapshot(FeePlan feePlan) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", feePlan.getId());
    snapshot.put("tenantId", feePlan.getTenantId());
    snapshot.put("academicYearId", feePlan.getAcademicYearId());
    snapshot.put("name", feePlan.getName());
    snapshot.put("description", feePlan.getDescription());
    snapshot.put("amount", feePlan.getAmount());
    snapshot.put("currency", feePlan.getCurrency());
    snapshot.put("applicableTo", feePlan.getApplicableTo());
    snapshot.put("dueDate", feePlan.getDueDate());
    snapshot.put("createdAt", feePlan.getCreatedAt());
    return snapshot;
  }
}
