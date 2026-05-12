package com.school.people.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "parent_student_link")
public class ParentStudentLink {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "parent_id", nullable = false, length = 26)
  private String parentId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "parent_id", insertable = false, updatable = false)
  private Profile parent;

  @Column(name = "student_id", nullable = false, length = 26)
  private String studentId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "student_id", insertable = false, updatable = false)
  private Profile student;

  @Column(length = 50)
  private String relationship;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected ParentStudentLink() {
  }

  private ParentStudentLink(String id, String tenantId, String parentId, String studentId, String relationship) {
    this.id = requireText(id, "id");
    this.tenantId = requireText(tenantId, "tenantId");
    this.parentId = requireText(parentId, "parentId");
    this.studentId = requireText(studentId, "studentId");
    this.relationship = trimToNull(relationship, 50);
  }

  public static ParentStudentLink create(String tenantId, String parentId, String studentId, String relationship) {
    return new ParentStudentLink(IdGenerator.ulid(), tenantId, parentId, studentId, relationship);
  }

  @PrePersist
  void onCreate() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  public String getId() {
    return id;
  }

  public String getTenantId() {
    return tenantId;
  }

  public String getParentId() {
    return parentId;
  }

  public String getStudentId() {
    return studentId;
  }

  public String getRelationship() {
    return relationship;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  private static String requireText(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalArgumentException(field + " is required");
    }
    return value.trim();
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
