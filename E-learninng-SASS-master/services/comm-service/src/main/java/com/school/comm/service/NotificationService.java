package com.school.comm.service;

import com.school.comm.api.InternalNotificationRequest;
import com.school.comm.api.NotificationResponse;
import com.school.comm.api.PageResponse;
import com.school.comm.domain.Notification;
import com.school.comm.repository.NotificationRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
  private final NotificationRepository notificationRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;

  public NotificationService(
      NotificationRepository notificationRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService
  ) {
    this.notificationRepository = notificationRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
  }

  @Transactional
  public NotificationResponse createInternalNotification(InternalNotificationRequest request) {
    return createNotification(
        request.tenantId(),
        request.recipientId(),
        request.type(),
        request.title(),
        request.body(),
        request.entityType(),
        request.entityId()
    );
  }

  @Transactional
  public NotificationResponse createNotification(
      String tenantId,
      String recipientId,
      String type,
      String title,
      String body,
      String entityType,
      String entityId
  ) {
    Notification saved = notificationRepository.save(
        Notification.create(tenantId, recipientId, type, title, body, entityType, entityId)
    );
    outboxService.append(
        saved.getTenantId(),
        "Notification",
        saved.getId(),
        "NOTIFICATION_CREATED",
        null,
        notificationSnapshot(saved)
    );
    return NotificationResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResponse<NotificationResponse> listVisibleNotifications(int page, int size) {
    PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    if (currentActorService.hasAnyRole("SUPER_ADMIN", "SCHOOL_ADMIN", "DIRECTION")) {
      return PageResponse.from(
          notificationRepository.findAllByTenantId(currentActorService.tenantId(), pageable),
          NotificationResponse::from
      );
    }
    return PageResponse.from(
        notificationRepository.findAllByTenantIdAndRecipientId(
            currentActorService.tenantId(),
            currentActorService.subject(),
            pageable
        ),
        NotificationResponse::from
    );
  }

  @Transactional
  public NotificationResponse markRead(String notificationId) {
    Notification notification = notificationRepository.findByTenantIdAndId(currentActorService.tenantId(), notificationId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Notification not found"));
    if (!notification.getRecipientId().equals(currentActorService.subject())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
    }
    notification.markRead();
    return NotificationResponse.from(notificationRepository.save(notification));
  }

  @Transactional
  public int markAllRead() {
    return notificationRepository.markAllRead(
        currentActorService.tenantId(),
        currentActorService.subject(),
        Instant.now()
    );
  }

  private Map<String, Object> notificationSnapshot(Notification notification) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("recipientId", notification.getRecipientId());
    snapshot.put("type", notification.getType());
    snapshot.put("title", notification.getTitle());
    snapshot.put("entityType", notification.getEntityType());
    snapshot.put("entityId", notification.getEntityId());
    return snapshot;
  }
}
