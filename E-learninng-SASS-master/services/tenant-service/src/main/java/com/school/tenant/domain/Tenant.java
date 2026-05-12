package com.school.tenant.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "tenant")
public class Tenant {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(nullable = false, length = 200)
  private String name;

  @Column(nullable = false, unique = true, length = 100)
  private String slug;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(length = 50)
  private String plan;

  @Column(name = "contact_email", length = 200)
  private String contactEmail;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected Tenant() {
  }

  private Tenant(String id, String name, String slug, String status, String plan, String contactEmail) {
    this.id = requireText(id, "id", 26);
    this.name = requireText(name, "name", 200);
    this.slug = requireText(slug, "slug", 100);
    this.status = requireText(status, "status", 20);
    this.plan = trimToNull(plan, 50);
    this.contactEmail = trimToNull(contactEmail, 200);
  }

  public static Tenant create(String name, String slug, String plan, String contactEmail) {
    return new Tenant(IdGenerator.ulid(), name, slug, "ACTIVE", plan, contactEmail);
  }

  public void updateStatus(String status) {
    this.status = requireText(status, "status", 20);
    this.updatedAt = Instant.now();
  }

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (createdAt == null) {
      createdAt = now;
    }
    if (updatedAt == null) {
      updatedAt = now;
    }
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }

  public String getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getSlug() {
    return slug;
  }

  public String getStatus() {
    return status;
  }

  public String getPlan() {
    return plan;
  }

  public String getContactEmail() {
    return contactEmail;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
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
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException("Value exceeds " + maxLength + " characters");
    }
    return trimmed;
  }
}
