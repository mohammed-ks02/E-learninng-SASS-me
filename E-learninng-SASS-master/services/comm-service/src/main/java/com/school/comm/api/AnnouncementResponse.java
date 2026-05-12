package com.school.comm.api;

import com.school.comm.domain.Announcement;
import java.time.Instant;

public record AnnouncementResponse(
    String id,
    String tenantId,
    String authorId,
    String scope,
    String targetClassId,
    String title,
    String body,
    boolean published,
    Instant publishedAt,
    Instant createdAt
) {
  public static AnnouncementResponse from(Announcement announcement) {
    return new AnnouncementResponse(
        announcement.getId(),
        announcement.getTenantId(),
        announcement.getAuthorId(),
        announcement.getScope(),
        announcement.getTargetClassId(),
        announcement.getTitle(),
        announcement.getBody(),
        announcement.isPublished(),
        announcement.getPublishedAt(),
        announcement.getCreatedAt()
    );
  }
}
