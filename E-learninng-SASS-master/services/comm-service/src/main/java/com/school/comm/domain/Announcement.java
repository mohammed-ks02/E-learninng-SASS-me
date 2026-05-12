package com.school.comm.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "announcement")
public class Announcement {
  public static final String SCOPE_SCHOOL = "SCHOOL";
  public static final String SCOPE_CLASS = "CLASS";

  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "author_id", nullable = false, length = 100)
  private String authorId;

  @Column(nullable = false, length = 20)
  private String scope;

  @Column(name = "target_class_id", length = 26)
  private String targetClassId;

  @Column(nullable = false, length = 500)
  private String title;

  @Column(nullable = false)
  private String body;

  @Column(nullable = false)
  private boolean published;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected Announcement() {
  }

  private Announcement(
      String id,
      String tenantId,
      String authorId,
      String scope,
      String targetClassId,
      String title,
      String body
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.authorId = requireText(authorId, "authorId", 100);
    this.scope = requireText(scope, "scope", 20);
    this.targetClassId = trimToNull(targetClassId, 26);
    this.title = requireText(title, "title", 500);
    this.body = requireText(body, "body", Integer.MAX_VALUE);
    this.published = true;
    this.publishedAt = Instant.now();
  }

  public static Announcement publish(
      String tenantId,
      String authorId,
      String scope,
      String targetClassId,
      String title,
      String body
  ) {
    return new Announcement(IdGenerator.ulid(), tenantId, authorId, scope, targetClassId, title, body);
  }

  @PrePersist
  void onCreate() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
    if (published && publishedAt == null) {
      publishedAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getAuthorId() {
    return authorId;
  }

  public String getScope() {
    return scope;
  }

  public String getTargetClassId() {
    return targetClassId;
  }

  public String getTitle() {
    return title;
  }

  public String getBody() {
    return body;
  }

  public boolean isPublished() {
    return published;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String fieldName, int maxLength) {
    String normalized = trimToNull(value, maxLength);
    if (normalized == null) {
      throw new IllegalArgumentException(fieldName + " is required");
    }
    return normalized;
  }

  private static String trimToNull(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (maxLength != Integer.MAX_VALUE && trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
