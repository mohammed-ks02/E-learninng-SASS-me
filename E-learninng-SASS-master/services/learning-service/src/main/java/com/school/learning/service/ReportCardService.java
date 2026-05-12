package com.school.learning.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.learning.api.GenerateReportCardRequest;
import com.school.learning.api.ReportCardPdfResponse;
import com.school.learning.api.ReportCardResponse;
import com.school.learning.client.CommMediaClient;
import com.school.learning.client.PeopleServiceClient;
import com.school.learning.domain.ReportCard;
import com.school.learning.repository.GradeRepository;
import com.school.learning.repository.ReportCardRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportCardService {
  private final ReportCardRepository reportCardRepository;
  private final GradeRepository gradeRepository;
  private final CurrentActorService currentActorService;
  private final PeopleServiceClient peopleServiceClient;
  private final CommMediaClient commMediaClient;
  private final ReportCardPdfGenerator reportCardPdfGenerator;
  private final OutboxService outboxService;
  private final AuditClient auditClient;
  private final RequestAuditContext requestAuditContext;

  public ReportCardService(
      ReportCardRepository reportCardRepository,
      GradeRepository gradeRepository,
      CurrentActorService currentActorService,
      PeopleServiceClient peopleServiceClient,
      CommMediaClient commMediaClient,
      ReportCardPdfGenerator reportCardPdfGenerator,
      OutboxService outboxService,
      AuditClient auditClient,
      RequestAuditContext requestAuditContext
  ) {
    this.reportCardRepository = reportCardRepository;
    this.gradeRepository = gradeRepository;
    this.currentActorService = currentActorService;
    this.peopleServiceClient = peopleServiceClient;
    this.commMediaClient = commMediaClient;
    this.reportCardPdfGenerator = reportCardPdfGenerator;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public ReportCardResponse generateReportCard(GenerateReportCardRequest request) {
    String tenantId = currentActorService.tenantId();
    String studentId = normalizeId(request.studentId(), "studentId");
    String academicYearId = normalizeId(request.academicYearId(), "academicYearId");

    List<GradeRepository.PublishedGradeView> publishedGrades = gradeRepository.findPublishedGradesByStudentIdAndAcademicYearId(
        tenantId,
        studentId,
        academicYearId
    );
    if (publishedGrades.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "No published grades found for student");
    }

    List<SubjectAverage> subjectAverages = calculateSubjectAverages(publishedGrades);
    BigDecimal overallAverage = calculateOverallAverage(publishedGrades);

    ReportCard reportCard = reportCardRepository.save(
        ReportCard.create(
            tenantId,
            studentId,
            academicYearId,
            trimToNull(request.termId()),
            overallAverage
        )
    );

    byte[] pdfBytes = reportCardPdfGenerator.generate(
        "Tenant " + tenantId,
        studentId,
        academicYearId,
        overallAverage,
        subjectAverages,
        Instant.now()
    );
    String mediaId = commMediaClient.uploadReportCardPdf(
        tenantId,
        "report-card-%s-%s.pdf".formatted(studentId, academicYearId),
        pdfBytes,
        requestAuditContext.correlationId()
    );

    reportCard.attachPdf(mediaId);
    ReportCard saved = reportCardRepository.save(reportCard);
    Map<String, Object> after = reportCardSnapshot(saved);
    outboxService.append(tenantId, "ReportCard", saved.getId(), "ReportCardGenerated", null, after);
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "REPORT_CARD_GENERATED",
        "ReportCard",
        saved.getId(),
        null,
        after,
        requestAuditContext.correlationId(),
        null
    ));
    return ReportCardResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<ReportCardResponse> listReportCards(String studentId, int page, int size) {
    String tenantId = currentActorService.tenantId();
    PageRequest pageRequest = pageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    String normalizedStudentId = trimToNull(studentId);
    Page<ReportCard> result;

    if (currentActorService.hasRole("PARENT")) {
      String parentId = currentActorService.subject();
      if (normalizedStudentId != null) {
        requireParentAccess(tenantId, parentId, normalizedStudentId);
        result = reportCardRepository.findAllByTenantIdAndStudentId(tenantId, normalizedStudentId, pageRequest);
      } else {
        List<String> childIds = peopleServiceClient.listChildIds(
            tenantId,
            parentId,
            requestAuditContext.correlationId()
        );
        if (childIds.isEmpty()) {
          return PageResult.empty(page, size);
        }
        result = reportCardRepository.findAllByTenantIdAndStudentIdIn(tenantId, childIds, pageRequest);
      }
    } else {
      result = normalizedStudentId == null
          ? reportCardRepository.findAllByTenantId(tenantId, pageRequest)
          : reportCardRepository.findAllByTenantIdAndStudentId(tenantId, normalizedStudentId, pageRequest);
    }

    return PageResult.from(result, ReportCardResponse::from);
  }

  @Transactional(readOnly = true)
  public ReportCardPdfResponse getReportCardPdf(String reportCardId) {
    ReportCard reportCard = requireAccessibleReportCard(reportCardId);
    if (trimToNull(reportCard.getPdfMediaId()) == null) {
      throw new DomainException(ErrorCode.CONFLICT, "Report card PDF is not generated yet");
    }

    CommMediaClient.DownloadUrl downloadUrl = commMediaClient.resolveDownloadUrl(
        reportCard.getTenantId(),
        reportCard.getPdfMediaId(),
        requestAuditContext.correlationId()
    );
    return new ReportCardPdfResponse(
        reportCard.getId(),
        downloadUrl.mediaId(),
        downloadUrl.url(),
        downloadUrl.expiresAt()
    );
  }

  @Transactional
  public ReportCardResponse publishReportCard(String reportCardId) {
    ReportCard reportCard = requireReportCard(reportCardId);
    Map<String, Object> before = reportCardSnapshot(reportCard);
    if (!reportCard.publish()) {
      return ReportCardResponse.from(reportCard);
    }

    ReportCard saved = reportCardRepository.save(reportCard);
    Map<String, Object> after = reportCardSnapshot(saved);
    outboxService.append(saved.getTenantId(), "ReportCard", saved.getId(), "ReportCardPublished", before, after);
    auditClient.record(new AuditEntry(
        saved.getTenantId(),
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "REPORT_CARD_PUBLISHED",
        "ReportCard",
        saved.getId(),
        before,
        after,
        requestAuditContext.correlationId(),
        null
    ));
    return ReportCardResponse.from(saved);
  }

  private ReportCard requireAccessibleReportCard(String reportCardId) {
    ReportCard reportCard = requireReportCard(reportCardId);
    if (currentActorService.hasRole("PARENT")) {
      requireParentAccess(reportCard.getTenantId(), currentActorService.subject(), reportCard.getStudentId());
    }
    return reportCard;
  }

  private ReportCard requireReportCard(String reportCardId) {
    return reportCardRepository.findByTenantIdAndId(
        currentActorService.tenantId(),
        normalizeId(reportCardId, "reportCardId")
    ).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Report card not found"));
  }

  private void requireParentAccess(String tenantId, String parentId, String studentId) {
    if (!peopleServiceClient.isLinked(tenantId, parentId, studentId, requestAuditContext.correlationId())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Parent can only access report cards for linked children");
    }
  }

  private List<SubjectAverage> calculateSubjectAverages(List<GradeRepository.PublishedGradeView> rows) {
    Map<String, WeightedTotals> totalsBySubject = new LinkedHashMap<>();
    for (GradeRepository.PublishedGradeView row : rows) {
      WeightedTotals totals = totalsBySubject.computeIfAbsent(row.getSubjectId(), ignored -> new WeightedTotals());
      totals.weightedScore = totals.weightedScore.add(row.getScore().multiply(row.getCoefficient()));
      totals.coefficient = totals.coefficient.add(row.getCoefficient());
    }
    return totalsBySubject.entrySet().stream()
        .map(entry -> new SubjectAverage(
            entry.getKey(),
            divide(entry.getValue().weightedScore, entry.getValue().coefficient),
            entry.getValue().coefficient.setScale(2, RoundingMode.HALF_UP)
        ))
        .toList();
  }

  private BigDecimal calculateOverallAverage(List<GradeRepository.PublishedGradeView> rows) {
    BigDecimal weightedScore = BigDecimal.ZERO;
    BigDecimal coefficients = BigDecimal.ZERO;
    for (GradeRepository.PublishedGradeView row : rows) {
      weightedScore = weightedScore.add(row.getScore().multiply(row.getCoefficient()));
      coefficients = coefficients.add(row.getCoefficient());
    }
    return divide(weightedScore, coefficients);
  }

  private BigDecimal divide(BigDecimal dividend, BigDecimal divisor) {
    if (divisor == null || divisor.signum() == 0) {
      return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
    return dividend.divide(divisor, 2, RoundingMode.HALF_UP);
  }

  private Map<String, Object> reportCardSnapshot(ReportCard reportCard) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", reportCard.getId());
    snapshot.put("tenantId", reportCard.getTenantId());
    snapshot.put("studentId", reportCard.getStudentId());
    snapshot.put("academicYearId", reportCard.getAcademicYearId());
    snapshot.put("termId", reportCard.getTermId());
    snapshot.put("overallAverage", reportCard.getOverallAverage());
    snapshot.put("pdfMediaId", reportCard.getPdfMediaId());
    snapshot.put("generatedAt", reportCard.getGeneratedAt());
    snapshot.put("published", reportCard.isPublished());
    snapshot.put("createdAt", reportCard.getCreatedAt());
    return snapshot;
  }

  private String normalizeId(String value, String field) {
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

  private static final class WeightedTotals {
    private BigDecimal weightedScore = BigDecimal.ZERO;
    private BigDecimal coefficient = BigDecimal.ZERO;
  }
}
