package com.school.people.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "profile")
public class Profile {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "keycloak_user_id", nullable = false, length = 100)
  private String keycloakUserId;

  @Column(nullable = false, length = 20)
  private String role;

  @Column(name = "first_name", nullable = false, length = 100)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 100)
  private String lastName;

  @Column(nullable = false, length = 200)
  private String email;

  @Column(length = 30)
  private String phone;

  @Column(name = "avatar_media_id", length = 26)
  private String avatarMediaId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected Profile() {
  }

  private Profile(
      String id,
      String tenantId,
      String keycloakUserId,
      String role,
      String firstName,
      String lastName,
      String email,
      String phone,
      String avatarMediaId,
      String status
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.keycloakUserId = requireText(keycloakUserId, "keycloakUserId", 100);
    this.role = requireText(role, "role", 20);
    this.firstName = requireText(firstName, "firstName", 100);
    this.lastName = requireText(lastName, "lastName", 100);
    this.email = requireText(email, "email", 200);
    this.phone = trimToNull(phone, 30);
    this.avatarMediaId = trimToNull(avatarMediaId, 26);
    this.status = requireText(status, "status", 20);
  }

  public static Profile create(
      String tenantId,
      String keycloakUserId,
      String role,
      String firstName,
      String lastName,
      String email,
      String phone,
      String avatarMediaId,
      String status
  ) {
    return new Profile(
        IdGenerator.ulid(),
        tenantId,
        keycloakUserId,
        role,
        firstName,
        lastName,
        email,
        phone,
        avatarMediaId,
        status
    );
  }

  public void update(
      String firstName,
      String lastName,
      String email,
      String phone,
      String avatarMediaId,
      String status
  ) {
    this.firstName = requireText(firstName, "firstName", 100);
    this.lastName = requireText(lastName, "lastName", 100);
    this.email = requireText(email, "email", 200);
    this.phone = trimToNull(phone, 30);
    this.avatarMediaId = trimToNull(avatarMediaId, 26);
    if (status != null) {
      this.status = requireText(status, "status", 20);
    }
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

  public String getTenantId() {
    return tenantId;
  }

  public String getKeycloakUserId() {
    return keycloakUserId;
  }

  public String getRole() {
    return role;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public String getEmail() {
    return email;
  }

  public String getPhone() {
    return phone;
  }

  public String getAvatarMediaId() {
    return avatarMediaId;
  }

  public String getStatus() {
    return status;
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
