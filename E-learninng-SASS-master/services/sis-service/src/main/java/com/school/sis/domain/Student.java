package com.school.sis.domain;

import com.school.core.util.IdGenerator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "student")
public class Student {
  @Id
  @Column(nullable = false, updatable = false, length = 26)
  private String id;

  @Column(name = "tenant_id", nullable = false, length = 26)
  private String tenantId;

  @Column(name = "keycloak_user_id", length = 100)
  private String keycloakUserId;

  @Column(name = "admission_id", length = 26)
  private String admissionId;

  @Column(name = "first_name", nullable = false, length = 100)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 100)
  private String lastName;

  @Column(name = "birth_date")
  private LocalDate birthDate;

  @Column(name = "class_group_id", length = 26)
  private String classGroupId;

  @Column(name = "level_id", length = 26)
  private String levelId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "medical_notes")
  private String medicalNotes;

  @Column(name = "enrolled_at")
  private Instant enrolledAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected Student() {
  }

  private Student(
      String id,
      String tenantId,
      String keycloakUserId,
      String admissionId,
      String firstName,
      String lastName,
      LocalDate birthDate,
      String classGroupId,
      String levelId,
      String medicalNotes
  ) {
    this.id = requireText(id, "id", 26);
    this.tenantId = requireText(tenantId, "tenantId", 26);
    this.keycloakUserId = trimToNull(keycloakUserId, 100);
    this.admissionId = requireText(admissionId, "admissionId", 26);
    this.firstName = requireText(firstName, "firstName", 100);
    this.lastName = requireText(lastName, "lastName", 100);
    this.birthDate = birthDate;
    this.classGroupId = trimToNull(classGroupId, 26);
    this.levelId = trimToNull(levelId, 26);
    this.status = "ACTIVE";
    this.medicalNotes = medicalNotes == null ? null : medicalNotes.trim();
    this.enrolledAt = Instant.now();
  }

  public static Student fromAdmission(
      AdmissionApplication admission,
      String keycloakUserId,
      String classGroupId,
      String medicalNotes
  ) {
    return new Student(
        IdGenerator.ulid(),
        admission.getTenantId(),
        keycloakUserId,
        admission.getId(),
        admission.getStudentFirstName(),
        admission.getStudentLastName(),
        admission.getStudentBirthDate(),
        classGroupId,
        admission.getLevelId(),
        medicalNotes
    );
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
    if (enrolledAt == null) {
      enrolledAt = now;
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

  public String getAdmissionId() {
    return admissionId;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public LocalDate getBirthDate() {
    return birthDate;
  }

  public String getClassGroupId() {
    return classGroupId;
  }

  public String getLevelId() {
    return levelId;
  }

  public String getStatus() {
    return status;
  }

  public String getMedicalNotes() {
    return medicalNotes;
  }

  public Instant getEnrolledAt() {
    return enrolledAt;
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
