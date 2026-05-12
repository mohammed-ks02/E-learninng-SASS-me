package com.school.sis.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.sis.api.AdmissionResponse;
import com.school.sis.api.ApproveAdmissionRequest;
import com.school.sis.api.PageResponse;
import com.school.sis.api.RejectAdmissionRequest;
import com.school.sis.api.StudentResponse;
import com.school.sis.api.SubmitAdmissionRequest;
import com.school.sis.domain.AdmissionApplication;
import com.school.sis.domain.Student;
import com.school.sis.repository.AdmissionApplicationRepository;
import com.school.sis.repository.StudentRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdmissionService {
  private static final Set<String> STATUS_FILTERS = Set.of(
      AdmissionApplication.STATUS_SUBMITTED,
      AdmissionApplication.STATUS_UNDER_REVIEW,
      AdmissionApplication.STATUS_APPROVED,
      AdmissionApplication.STATUS_REJECTED,
      AdmissionApplication.STATUS_WITHDRAWN
  );
  private static final Set<String> SORTABLE_FIELDS = Set.of("submittedAt", "createdAt", "updatedAt", "status");

  private final AdmissionApplicationRepository admissionApplicationRepository;
  private final StudentRepository studentRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;

  public AdmissionService(
      AdmissionApplicationRepository admissionApplicationRepository,
      StudentRepository studentRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService
  ) {
    this.admissionApplicationRepository = admissionApplicationRepository;
    this.studentRepository = studentRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
  }

  @Transactional
  public AdmissionResponse submitAdmission(SubmitAdmissionRequest request) {
    String tenantId = currentActorService.tenantId();
    String actorId = currentActorService.subject();
    if (!actorId.equals(request.parentId())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Parent can only submit an admission for self");
    }

    AdmissionApplication admission = admissionApplicationRepository.save(
        AdmissionApplication.submit(
            tenantId,
            request.academicYearId(),
            request.levelId(),
            request.studentFirstName(),
            request.studentLastName(),
            request.studentBirthDate(),
            request.parentId()
        )
    );

    outboxService.append(
        tenantId,
        "Admission",
        admission.getId(),
        "AdmissionSubmitted",
        null,
        admissionSnapshot(admission)
    );
    return AdmissionResponse.from(admission);
  }

  @Transactional(readOnly = true)
  public AdmissionResponse getAdmission(String admissionId) {
    return AdmissionResponse.from(requireReadableAdmission(admissionId));
  }

  @Transactional(readOnly = true)
  public PageResponse<AdmissionResponse> listAdmissions(String status, int page, int size, String sort) {
    String tenantId = currentActorService.tenantId();
    PageRequest pageRequest = pageRequest(page, size, sort);
    Page<AdmissionApplication> result;
    if (status == null || status.isBlank()) {
      result = admissionApplicationRepository.findAllByTenantId(tenantId, pageRequest);
    } else {
      String normalizedStatus = normalizeStatus(status, "status");
      result = admissionApplicationRepository.findAllByTenantIdAndStatus(tenantId, normalizedStatus, pageRequest);
    }
    return PageResponse.from(result, AdmissionResponse::from);
  }

  @Transactional
  public AdmissionResponse reviewAdmission(String admissionId) {
    AdmissionApplication admission = requireAdmission(admissionId);
    requireTransition(admission, AdmissionApplication.STATUS_UNDER_REVIEW);
    Map<String, Object> before = admissionSnapshot(admission);

    admission.markUnderReview(currentActorService.subject());
    AdmissionApplication saved = admissionApplicationRepository.save(admission);
    outboxService.append(
        saved.getTenantId(),
        "Admission",
        saved.getId(),
        "AdmissionStatusChanged",
        before,
        admissionSnapshot(saved)
    );
    return AdmissionResponse.from(saved);
  }

  @Transactional
  public StudentResponse approveAdmission(String admissionId, ApproveAdmissionRequest request) {
    AdmissionApplication admission = requireAdmission(admissionId);
    requireTransition(admission, AdmissionApplication.STATUS_APPROVED);
    if (studentRepository.findByTenantIdAndAdmissionId(admission.getTenantId(), admission.getId()).isPresent()) {
      throw new DomainException(ErrorCode.CONFLICT, "Student already exists for admission");
    }

    Map<String, Object> before = admissionSnapshot(admission);
    admission.approve(currentActorService.subject());
    AdmissionApplication savedAdmission = admissionApplicationRepository.save(admission);

    Student student = studentRepository.save(
        Student.fromAdmission(
            savedAdmission,
            request == null ? null : request.keycloakUserId(),
            request == null ? null : request.classGroupId(),
            request == null ? null : request.medicalNotes()
        )
    );

    outboxService.append(
        savedAdmission.getTenantId(),
        "Admission",
        savedAdmission.getId(),
        "AdmissionStatusChanged",
        before,
        admissionSnapshot(savedAdmission)
    );
    outboxService.append(
        savedAdmission.getTenantId(),
        "Student",
        student.getId(),
        "StudentCreated",
        null,
        studentSnapshot(student)
    );
    outboxService.append(
        savedAdmission.getTenantId(),
        "Admission",
        savedAdmission.getId(),
        "ADMISSION_APPROVED",
        statusSnapshot(before),
        statusSnapshot(admissionSnapshot(savedAdmission))
    );
    return StudentResponse.from(student);
  }

  @Transactional
  public AdmissionResponse rejectAdmission(String admissionId, RejectAdmissionRequest request) {
    AdmissionApplication admission = requireAdmission(admissionId);
    requireTransition(admission, AdmissionApplication.STATUS_REJECTED);
    Map<String, Object> before = admissionSnapshot(admission);

    admission.reject(request.reason(), currentActorService.subject());
    AdmissionApplication saved = admissionApplicationRepository.save(admission);

    outboxService.append(
        saved.getTenantId(),
        "Admission",
        saved.getId(),
        "AdmissionStatusChanged",
        before,
        admissionSnapshot(saved)
    );
    outboxService.append(
        saved.getTenantId(),
        "Admission",
        saved.getId(),
        "ADMISSION_REJECTED",
        statusSnapshot(before),
        statusSnapshot(admissionSnapshot(saved))
    );
    return AdmissionResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public AdmissionApplication requireAdmission(String admissionId) {
    return admissionApplicationRepository.findByTenantIdAndId(currentActorService.tenantId(), admissionId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Admission not found"));
  }

  @Transactional(readOnly = true)
  public AdmissionApplication requireReadableAdmission(String admissionId) {
    AdmissionApplication admission = requireAdmission(admissionId);
    requireReadAccess(admission);
    return admission;
  }

  public void requireReadAccess(AdmissionApplication admission) {
    if (currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION")) {
      return;
    }
    if (currentActorService.hasRole("PARENT") && currentActorService.subject().equals(admission.getParentId())) {
      return;
    }
    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  private void requireTransition(AdmissionApplication admission, String targetStatus) {
    String currentStatus = admission.getStatus();
    boolean valid = switch (currentStatus) {
      case AdmissionApplication.STATUS_SUBMITTED ->
          AdmissionApplication.STATUS_UNDER_REVIEW.equals(targetStatus)
              || AdmissionApplication.STATUS_APPROVED.equals(targetStatus)
              || AdmissionApplication.STATUS_REJECTED.equals(targetStatus);
      case AdmissionApplication.STATUS_UNDER_REVIEW ->
          AdmissionApplication.STATUS_APPROVED.equals(targetStatus)
              || AdmissionApplication.STATUS_REJECTED.equals(targetStatus);
      default -> false;
    };
    if (!valid) {
      throw validationError(
          "status",
          "Invalid admission status transition from %s to %s".formatted(currentStatus, targetStatus)
      );
    }
  }

  private PageRequest pageRequest(int page, int size, String sort) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0 || size > 100) {
      throw validationError("size", "size must be between 1 and 100");
    }

    String field = "submittedAt";
    Sort.Direction direction = Sort.Direction.DESC;
    if (sort != null && !sort.isBlank()) {
      String[] parts = sort.split(",", 2);
      field = parts[0].trim();
      if (parts.length > 1) {
        direction = "asc".equalsIgnoreCase(parts[1].trim()) ? Sort.Direction.ASC : Sort.Direction.DESC;
      }
    }

    if (!SORTABLE_FIELDS.contains(field)) {
      throw validationError("sort", "Unsupported sort field");
    }
    return PageRequest.of(page, size, Sort.by(direction, field));
  }

  private String normalizeStatus(String status, String field) {
    String normalized = status == null ? null : status.trim().toUpperCase(Locale.ROOT);
    if (normalized == null || normalized.isBlank() || !STATUS_FILTERS.contains(normalized)) {
      throw validationError(field, "Unsupported status");
    }
    return normalized;
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }

  private Map<String, Object> admissionSnapshot(AdmissionApplication admission) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", admission.getId());
    snapshot.put("tenantId", admission.getTenantId());
    snapshot.put("academicYearId", admission.getAcademicYearId());
    snapshot.put("levelId", admission.getLevelId());
    snapshot.put("studentFirstName", admission.getStudentFirstName());
    snapshot.put("studentLastName", admission.getStudentLastName());
    snapshot.put("studentBirthDate", admission.getStudentBirthDate());
    snapshot.put("parentId", admission.getParentId());
    snapshot.put("status", admission.getStatus());
    snapshot.put("rejectionReason", admission.getRejectionReason());
    snapshot.put("submittedAt", admission.getSubmittedAt());
    snapshot.put("reviewedAt", admission.getReviewedAt());
    snapshot.put("reviewedBy", admission.getReviewedBy());
    snapshot.put("createdAt", admission.getCreatedAt());
    snapshot.put("updatedAt", admission.getUpdatedAt());
    return snapshot;
  }

  private Map<String, Object> studentSnapshot(Student student) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", student.getId());
    snapshot.put("tenantId", student.getTenantId());
    snapshot.put("keycloakUserId", student.getKeycloakUserId());
    snapshot.put("admissionId", student.getAdmissionId());
    snapshot.put("firstName", student.getFirstName());
    snapshot.put("lastName", student.getLastName());
    snapshot.put("birthDate", student.getBirthDate());
    snapshot.put("classGroupId", student.getClassGroupId());
    snapshot.put("levelId", student.getLevelId());
    snapshot.put("status", student.getStatus());
    snapshot.put("enrolledAt", student.getEnrolledAt());
    snapshot.put("createdAt", student.getCreatedAt());
    snapshot.put("updatedAt", student.getUpdatedAt());
    return snapshot;
  }

  private Map<String, Object> statusSnapshot(Map<String, Object> snapshot) {
    Map<String, Object> status = new LinkedHashMap<>();
    status.put("status", snapshot.get("status"));
    status.put("rejectionReason", snapshot.get("rejectionReason"));
    return status;
  }
}
