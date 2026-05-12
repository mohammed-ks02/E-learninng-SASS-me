package com.school.learning.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.learning.api.AssessmentResponse;
import com.school.learning.api.BulkGradesRequest;
import com.school.learning.api.CreateAssessmentRequest;
import com.school.learning.api.GradeEntryRequest;
import com.school.learning.api.GradeResponse;
import com.school.learning.domain.Assessment;
import com.school.learning.domain.Grade;
import com.school.learning.repository.AssessmentRepository;
import com.school.learning.repository.GradeRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssessmentService {
  private final AssessmentRepository assessmentRepository;
  private final GradeRepository gradeRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;
  private final AuditClient auditClient;
  private final RequestAuditContext requestAuditContext;

  public AssessmentService(
      AssessmentRepository assessmentRepository,
      GradeRepository gradeRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService,
      AuditClient auditClient,
      RequestAuditContext requestAuditContext
  ) {
    this.assessmentRepository = assessmentRepository;
    this.gradeRepository = gradeRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public AssessmentResponse createAssessment(CreateAssessmentRequest request) {
    String tenantId = currentActorService.tenantId();
    String teacherId = currentActorService.subject();
    Assessment assessment = assessmentRepository.save(
        Assessment.create(
            tenantId,
            normalizeId(request.academicYearId(), "academicYearId"),
            normalizeId(request.classGroupId(), "classGroupId"),
            normalizeId(request.subjectId(), "subjectId"),
            teacherId,
            normalizeText(request.title(), "title"),
            request.assessmentDate(),
            request.maxScore(),
            request.coefficient()
        )
    );

    Map<String, Object> after = assessmentSnapshot(assessment);
    outboxService.append(tenantId, "Assessment", assessment.getId(), "AssessmentCreated", null, after);
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "ASSESSMENT_CREATED",
        "Assessment",
        assessment.getId(),
        null,
        after,
        requestAuditContext.correlationId(),
        null
    ));
    return AssessmentResponse.from(assessment);
  }

  @Transactional(readOnly = true)
  public PageResult<AssessmentResponse> listAssessments(String classGroupId, int page, int size) {
    String tenantId = currentActorService.tenantId();
    String normalizedClassGroupId = normalizeId(classGroupId, "classGroupId");
    PageRequest pageRequest = pageRequest(
        page,
        size,
        Sort.by(Sort.Direction.DESC, "assessmentDate").and(Sort.by(Sort.Direction.DESC, "createdAt"))
    );

    Page<Assessment> result = currentActorService.hasRole("TEACHER")
        ? assessmentRepository.findAllByTenantIdAndClassGroupIdAndTeacherId(
            tenantId,
            normalizedClassGroupId,
            currentActorService.subject(),
            pageRequest
        )
        : assessmentRepository.findAllByTenantIdAndClassGroupId(tenantId, normalizedClassGroupId, pageRequest);

    return PageResult.from(result, AssessmentResponse::from);
  }

  @Transactional
  public List<GradeResponse> upsertGrades(String assessmentId, BulkGradesRequest request) {
    Assessment assessment = requireOwnedAssessment(assessmentId);
    List<GradeEntryRequest> entries = request.grades() == null ? List.of() : request.grades();
    validateDuplicateStudents(entries);

    String tenantId = assessment.getTenantId();
    String actorId = currentActorService.subject();
    Map<String, Grade> existingByStudentId = gradeRepository
        .findAllByTenantIdAndAssessmentIdAndStudentIdIn(
            tenantId,
            assessment.getId(),
            entries.stream().map(GradeEntryRequest::studentId).toList()
        )
        .stream()
        .collect(java.util.stream.Collectors.toMap(Grade::getStudentId, grade -> grade));

    List<Grade> gradesToSave = new ArrayList<>();
    for (GradeEntryRequest entry : entries) {
      String studentId = normalizeId(entry.studentId(), "studentId");
      validateScore(entry.score(), assessment.getMaxScore());

      Grade existing = existingByStudentId.get(studentId);
      if (existing == null) {
        gradesToSave.add(
            Grade.create(
                tenantId,
                assessment.getId(),
                studentId,
                entry.score(),
                entry.comment(),
                actorId
            )
        );
        continue;
      }

      boolean changed = hasChanged(existing, entry);
      if (assessment.isPublished() && changed) {
        throw new DomainException(
            ErrorCode.CONFLICT,
            "Published grades are immutable. Open a correction request instead."
        );
      }

      if (changed) {
        existing.update(actorId, entry.score(), entry.comment());
      }
      gradesToSave.add(existing);
    }

    List<Grade> saved = gradeRepository.saveAll(gradesToSave);
    outboxService.append(
        tenantId,
        "Assessment",
        assessment.getId(),
        "GradesUpserted",
        null,
        saved.stream().map(this::gradeSnapshot).toList()
    );

    return saved.stream()
        .sorted(Comparator.comparing(Grade::getStudentId))
        .map(GradeResponse::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public PageResult<GradeResponse> listGrades(String assessmentId, int page, int size) {
    Assessment assessment = requireReadableAssessment(assessmentId);
    Page<Grade> result = gradeRepository.findAllByTenantIdAndAssessmentId(
        assessment.getTenantId(),
        assessment.getId(),
        pageRequest(page, size, Sort.by(Sort.Direction.ASC, "studentId"))
    );
    return PageResult.from(result, GradeResponse::from);
  }

  @Transactional
  public AssessmentResponse publishAssessment(String assessmentId) {
    Assessment assessment = requireOwnedAssessment(assessmentId);
    Map<String, Object> before = assessmentSnapshot(assessment);
    if (!assessment.publish()) {
      return AssessmentResponse.from(assessment);
    }

    Assessment saved = assessmentRepository.save(assessment);
    Map<String, Object> after = assessmentSnapshot(saved);
    outboxService.append(saved.getTenantId(), "Assessment", saved.getId(), "GradePublished", before, after);
    auditClient.record(new AuditEntry(
        saved.getTenantId(),
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "GRADE_PUBLISHED",
        "Assessment",
        saved.getId(),
        before,
        after,
        requestAuditContext.correlationId(),
        null
    ));
    return AssessmentResponse.from(saved);
  }

  private Assessment requireReadableAssessment(String assessmentId) {
    Assessment assessment = requireAssessment(assessmentId);
    if (currentActorService.hasRole("TEACHER") && !assessment.getTeacherId().equals(currentActorService.subject())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Teacher can only access own assessments");
    }
    return assessment;
  }

  private Assessment requireOwnedAssessment(String assessmentId) {
    Assessment assessment = requireAssessment(assessmentId);
    if (!assessment.getTeacherId().equals(currentActorService.subject())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Assessment does not belong to authenticated teacher");
    }
    return assessment;
  }

  private Assessment requireAssessment(String assessmentId) {
    return assessmentRepository.findByTenantIdAndId(
        currentActorService.tenantId(),
        normalizeId(assessmentId, "assessmentId")
    ).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Assessment not found"));
  }

  private void validateScore(BigDecimal score, BigDecimal maxScore) {
    if (score == null || score.signum() < 0 || score.compareTo(maxScore) > 0) {
      throw validationError("score", "score must be between 0 and maxScore");
    }
  }

  private void validateDuplicateStudents(List<GradeEntryRequest> entries) {
    Set<String> seen = new LinkedHashSet<>();
    for (GradeEntryRequest entry : entries) {
      String studentId = normalizeId(entry.studentId(), "studentId");
      if (!seen.add(studentId)) {
        throw validationError("studentId", "Duplicate studentId in bulk payload");
      }
    }
  }

  private boolean hasChanged(Grade grade, GradeEntryRequest entry) {
    String normalizedExistingComment = trimToNull(grade.getComment());
    String normalizedIncomingComment = trimToNull(entry.comment());
    return grade.getScore().compareTo(entry.score().setScale(2, java.math.RoundingMode.HALF_UP)) != 0
        || !java.util.Objects.equals(normalizedExistingComment, normalizedIncomingComment);
  }

  private Map<String, Object> assessmentSnapshot(Assessment assessment) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", assessment.getId());
    snapshot.put("tenantId", assessment.getTenantId());
    snapshot.put("academicYearId", assessment.getAcademicYearId());
    snapshot.put("classGroupId", assessment.getClassGroupId());
    snapshot.put("subjectId", assessment.getSubjectId());
    snapshot.put("teacherId", assessment.getTeacherId());
    snapshot.put("title", assessment.getTitle());
    snapshot.put("assessmentDate", assessment.getAssessmentDate());
    snapshot.put("maxScore", assessment.getMaxScore());
    snapshot.put("coefficient", assessment.getCoefficient());
    snapshot.put("published", assessment.isPublished());
    snapshot.put("publishedAt", assessment.getPublishedAt());
    snapshot.put("createdAt", assessment.getCreatedAt());
    return snapshot;
  }

  private Map<String, Object> gradeSnapshot(Grade grade) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", grade.getId());
    snapshot.put("tenantId", grade.getTenantId());
    snapshot.put("assessmentId", grade.getAssessmentId());
    snapshot.put("studentId", grade.getStudentId());
    snapshot.put("score", grade.getScore());
    snapshot.put("comment", grade.getComment());
    snapshot.put("enteredBy", grade.getEnteredBy());
    snapshot.put("enteredAt", grade.getEnteredAt());
    snapshot.put("updatedAt", grade.getUpdatedAt());
    return snapshot;
  }

  private String normalizeId(String value, String field) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw validationError(field, field + " is required");
    }
    return normalized;
  }

  private String normalizeText(String value, String field) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw validationError(field, field + " is required");
    }
    return normalized;
  }

  private String trimToNull(String value) {
    if (value == null || value.trim().isEmpty()) {
      return null;
    }
    return value.trim();
  }

  private PageRequest pageRequest(int page, int size, Sort sort) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0 || size > 100) {
      throw validationError("size", "size must be between 1 and 100");
    }
    return PageRequest.of(page, size, sort);
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }
}
