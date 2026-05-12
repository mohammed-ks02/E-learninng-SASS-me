package com.school.comm.service;

import com.school.comm.api.AnnouncementResponse;
import com.school.comm.api.CreateAnnouncementRequest;
import com.school.comm.api.PageResponse;
import com.school.comm.domain.Announcement;
import com.school.comm.repository.AnnouncementRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnnouncementService {
  private final AnnouncementRepository announcementRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;

  public AnnouncementService(
      AnnouncementRepository announcementRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService
  ) {
    this.announcementRepository = announcementRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
  }

  @Transactional
  public AnnouncementResponse createAnnouncement(CreateAnnouncementRequest request) {
    String scope = request.scope().trim().toUpperCase();
    if (!Announcement.SCOPE_SCHOOL.equals(scope) && !Announcement.SCOPE_CLASS.equals(scope)) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "Unsupported announcement scope");
    }
    if (currentActorService.hasRole("TEACHER")) {
      if (!Announcement.SCOPE_CLASS.equals(scope) || request.targetClassId() == null || request.targetClassId().isBlank()) {
        throw new DomainException(ErrorCode.FORBIDDEN, "Teachers can only publish class announcements");
      }
    } else if (Announcement.SCOPE_CLASS.equals(scope) && (request.targetClassId() == null || request.targetClassId().isBlank())) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "targetClassId is required for class announcements");
    }

    Announcement saved = announcementRepository.save(
        Announcement.publish(
            currentActorService.tenantId(),
            currentActorService.subject(),
            scope,
            request.targetClassId(),
            request.title(),
            request.body()
        )
    );
    outboxService.append(
        saved.getTenantId(),
        "Announcement",
        saved.getId(),
        "ANNOUNCEMENT_PUBLISHED",
        null,
        announcementSnapshot(saved)
    );
    return AnnouncementResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResponse<AnnouncementResponse> listAnnouncements(String targetClassId, int page, int size) {
    PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "publishedAt"));
    if (currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION")) {
      return PageResponse.from(
          announcementRepository.findAllByTenantId(currentActorService.tenantId(), pageable),
          AnnouncementResponse::from
      );
    }

    if (targetClassId != null && !targetClassId.isBlank()) {
      return PageResponse.from(
          announcementRepository.findVisibleForClass(currentActorService.tenantId(), targetClassId, pageable),
          AnnouncementResponse::from
      );
    }

    return PageResponse.from(
        announcementRepository.findAllByTenantIdAndPublishedTrueAndScope(
            currentActorService.tenantId(),
            Announcement.SCOPE_SCHOOL,
            pageable
        ),
        AnnouncementResponse::from
    );
  }

  private Map<String, Object> announcementSnapshot(Announcement announcement) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("scope", announcement.getScope());
    snapshot.put("targetClassId", announcement.getTargetClassId());
    snapshot.put("title", announcement.getTitle());
    snapshot.put("published", announcement.isPublished());
    snapshot.put("publishedAt", announcement.getPublishedAt());
    return snapshot;
  }
}
