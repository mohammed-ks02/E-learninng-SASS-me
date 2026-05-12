package com.school.comm.service;

import com.school.comm.api.NotificationPreferenceRequest;
import com.school.comm.api.NotificationPreferenceResponse;
import com.school.comm.domain.NotificationPreference;
import com.school.comm.repository.NotificationPreferenceRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceService {
  private final NotificationPreferenceRepository notificationPreferenceRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;

  public NotificationPreferenceService(
      NotificationPreferenceRepository notificationPreferenceRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService
  ) {
    this.notificationPreferenceRepository = notificationPreferenceRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
  }

  @Transactional(readOnly = true)
  public com.school.comm.api.PageResponse<NotificationPreferenceResponse> listPreferences(int page, int size) {
    return com.school.comm.api.PageResponse.from(
        notificationPreferenceRepository.findAllByTenantIdAndUserId(
            currentActorService.tenantId(),
            currentActorService.subject(),
            pageRequest(page, size)
        ),
        NotificationPreferenceResponse::from
    );
  }

  @Transactional
  public List<NotificationPreferenceResponse> updatePreferences(List<NotificationPreferenceRequest> request) {
    if (request == null) {
      throw validationError("request", "request body is required");
    }

    String tenantId = currentActorService.tenantId();
    String userId = currentActorService.subject();
    List<NotificationPreferenceResponse> response = new ArrayList<>();

    for (NotificationPreferenceRequest row : request) {
      String eventType = normalizeEventType(row.eventType());
      NotificationPreference preference = notificationPreferenceRepository.findByTenantIdAndUserIdAndEventType(
              tenantId,
              userId,
              eventType
          )
          .orElse(null);

      Map<String, Object> before = preference == null ? null : preferenceSnapshot(preference);
      if (preference == null) {
        preference = NotificationPreference.create(
            tenantId,
            userId,
            eventType,
            row.inApp(),
            row.email(),
            row.sms()
        );
      } else {
        preference.update(row.inApp(), row.email(), row.sms());
      }

      NotificationPreference saved = notificationPreferenceRepository.save(preference);
      outboxService.append(
          tenantId,
          "NotificationPreference",
          saved.getId(),
          "NOTIFICATION_PREFERENCE_UPDATED",
          before,
          preferenceSnapshot(saved)
      );
      response.add(NotificationPreferenceResponse.from(saved));
    }

    return response.stream()
        .sorted(java.util.Comparator.comparing(NotificationPreferenceResponse::eventType))
        .toList();
  }

  @Transactional(readOnly = true)
  public boolean allowsInApp(String tenantId, String userId, String eventType) {
    String normalizedTenantId = trimToNull(tenantId);
    String normalizedUserId = trimToNull(userId);
    String normalizedEventType = trimToNull(eventType);
    if (normalizedTenantId == null || normalizedUserId == null || normalizedEventType == null) {
      return true;
    }

    return notificationPreferenceRepository.findByTenantIdAndUserIdAndEventType(
            normalizedTenantId,
            normalizedUserId,
            normalizedEventType
        )
        .map(NotificationPreference::isInApp)
        .orElse(true);
  }

  private Map<String, Object> preferenceSnapshot(NotificationPreference preference) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("userId", preference.getUserId());
    snapshot.put("eventType", preference.getEventType());
    snapshot.put("inApp", preference.isInApp());
    snapshot.put("email", preference.isEmail());
    snapshot.put("sms", preference.isSms());
    return snapshot;
  }

  private String normalizeEventType(String value) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw validationError("eventType", "eventType is required");
    }
    return normalized;
  }

  private String trimToNull(String value) {
    if (value == null || value.trim().isEmpty()) {
      return null;
    }
    return value.trim();
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(ErrorCode.BAD_REQUEST, message, List.of(ValidationError.of(field, message)));
  }

  private PageRequest pageRequest(int page, int size) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0 || size > 100) {
      throw validationError("size", "size must be between 1 and 100");
    }
    return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "eventType").and(Sort.by(Sort.Direction.ASC, "id")));
  }
}
