package com.school.sis.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.sis.api.AttendanceMarkRequest;
import com.school.sis.api.AttendanceRecordResponse;
import com.school.sis.api.AttendanceSessionResponse;
import com.school.sis.api.BulkAttendanceMarkRequest;
import com.school.sis.api.CreateAttendanceSessionRequest;
import com.school.sis.api.PageResponse;
import com.school.sis.api.StudentAttendanceSummaryResponse;
import com.school.sis.domain.AdmissionApplication;
import com.school.sis.domain.AttendanceRecord;
import com.school.sis.domain.AttendanceSession;
import com.school.sis.domain.Student;
import com.school.sis.repository.AdmissionApplicationRepository;
import com.school.sis.repository.AttendanceRecordRepository;
import com.school.sis.repository.AttendanceSessionRepository;
import com.school.sis.repository.StudentRepository;
import java.time.LocalDate;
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
public class AttendanceService {
  private static final Set<String> ALLOWED_STATUSES = Set.of("PRESENT", "ABSENT", "LATE", "EXCUSED");

  private final AttendanceSessionRepository attendanceSessionRepository;
  private final AttendanceRecordRepository attendanceRecordRepository;
  private final StudentRepository studentRepository;
  private final AdmissionApplicationRepository admissionApplicationRepository;
  private final CurrentActorService currentActorService;
  private final AttendanceSettingsService attendanceSettingsService;
  private final RequestAuditContext requestAuditContext;
  private final OutboxService outboxService;
  private final CommNotificationClient commNotificationClient;

  public AttendanceService(
      AttendanceSessionRepository attendanceSessionRepository,
      AttendanceRecordRepository attendanceRecordRepository,
      StudentRepository studentRepository,
      AdmissionApplicationRepository admissionApplicationRepository,
      CurrentActorService currentActorService,
      AttendanceSettingsService attendanceSettingsService,
      RequestAuditContext requestAuditContext,
      OutboxService outboxService,
      CommNotificationClient commNotificationClient
  ) {
    this.attendanceSessionRepository = attendanceSessionRepository;
    this.attendanceRecordRepository = attendanceRecordRepository;
    this.studentRepository = studentRepository;
    this.admissionApplicationRepository = admissionApplicationRepository;
    this.currentActorService = currentActorService;
    this.attendanceSettingsService = attendanceSettingsService;
    this.requestAuditContext = requestAuditContext;
    this.outboxService = outboxService;
    this.commNotificationClient = commNotificationClient;
  }

  @Transactional
  public AttendanceSessionResponse createSession(CreateAttendanceSessionRequest request) {
    String tenantId = currentActorService.tenantId();
    String teacherId = currentActorService.subject();
    AttendanceSession session = attendanceSessionRepository.save(
        AttendanceSession.create(
            tenantId,
            request.classGroupId(),
            request.subjectId(),
            teacherId,
            request.sessionDate(),
            request.startTime(),
            request.endTime()
        )
    );
    outboxService.append(
        tenantId,
        "AttendanceSession",
        session.getId(),
        "AttendanceSessionCreated",
        null,
        sessionSnapshot(session)
    );
    return AttendanceSessionResponse.from(session);
  }

  @Transactional
  public List<AttendanceRecordResponse> bulkMarkAttendance(String sessionId, BulkAttendanceMarkRequest request) {
    AttendanceSession session = requireTeacherOwnedSession(sessionId);
    if (AttendanceSession.STATUS_CLOSED.equals(session.getStatus())) {
      outboxService.appendInNewTransaction(
          session.getTenantId(),
          "AttendanceSession",
          session.getId(),
          "ATTENDANCE_EDITED_AFTER_CLOSE",
          sessionSnapshot(session),
          Map.of("attemptedRecordCount", request.records().size())
      );
      throw validationError("status", "Attendance session is closed");
    }

    List<AttendanceRecordResponse> responses = request.records().stream()
        .map(record -> upsertRecord(session, record))
        .toList();

    request.records().stream()
        .map(AttendanceMarkRequest::studentId)
        .distinct()
        .forEach(studentId -> checkAbsenceThreshold(studentId, session.getTenantId()));

    outboxService.append(
        session.getTenantId(),
        "AttendanceSession",
        session.getId(),
        "AttendanceMarked",
        null,
        Map.of(
            "sessionId", session.getId(),
            "recordCount", request.records().size(),
            "studentIds", request.records().stream().map(AttendanceMarkRequest::studentId).distinct().toList()
        )
    );
    return responses;
  }

  @Transactional
  public AttendanceSessionResponse closeSession(String sessionId) {
    AttendanceSession session = requireTeacherOwnedSession(sessionId);
    if (AttendanceSession.STATUS_CLOSED.equals(session.getStatus())) {
      throw validationError("status", "Attendance session is already closed");
    }
    session.close();
    AttendanceSession saved = attendanceSessionRepository.save(session);
    outboxService.append(
        saved.getTenantId(),
        "AttendanceSession",
        saved.getId(),
        "AttendanceSessionClosed",
        null,
        sessionSnapshot(saved)
    );
    return AttendanceSessionResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResponse<AttendanceSessionResponse> listSessions(
      String classGroupId,
      LocalDate date,
      int page,
      int size
  ) {
    PageRequest pageRequest = pageRequest(page, size);
    String tenantId = currentActorService.tenantId();
    Page<AttendanceSession> result;

    if (currentActorService.hasRole("TEACHER")) {
      String teacherId = currentActorService.subject();
      if (classGroupId != null && date != null) {
        result = attendanceSessionRepository.findAllByTenantIdAndTeacherIdAndClassGroupIdAndSessionDate(
            tenantId,
            teacherId,
            classGroupId,
            date,
            pageRequest
        );
      } else if (classGroupId != null) {
        result = attendanceSessionRepository.findAllByTenantIdAndTeacherIdAndClassGroupId(
            tenantId,
            teacherId,
            classGroupId,
            pageRequest
        );
      } else if (date != null) {
        result = attendanceSessionRepository.findAllByTenantIdAndTeacherIdAndSessionDate(
            tenantId,
            teacherId,
            date,
            pageRequest
        );
      } else {
        result = attendanceSessionRepository.findAllByTenantIdAndTeacherId(tenantId, teacherId, pageRequest);
      }
    } else {
      if (classGroupId != null && date != null) {
        result = attendanceSessionRepository.findAllByTenantIdAndClassGroupIdAndSessionDate(
            tenantId,
            classGroupId,
            date,
            pageRequest
        );
      } else if (classGroupId != null) {
        result = attendanceSessionRepository.findAllByTenantIdAndClassGroupId(tenantId, classGroupId, pageRequest);
      } else if (date != null) {
        result = attendanceSessionRepository.findAllByTenantIdAndSessionDate(tenantId, date, pageRequest);
      } else {
        result = attendanceSessionRepository.findAllByTenantId(tenantId, pageRequest);
      }
    }

    return PageResponse.from(result, AttendanceSessionResponse::from);
  }

  @Transactional(readOnly = true)
  public PageResponse<AttendanceRecordResponse> getSessionRecords(String sessionId, int page, int size) {
    AttendanceSession session = requireReadableSession(sessionId);
    PageRequest pageRequest = pageRequest(
        page,
        size,
        Sort.by(Sort.Direction.ASC, "markedAt").and(Sort.by(Sort.Direction.ASC, "id"))
    );
    return PageResponse.from(
        attendanceRecordRepository.findAllByTenantIdAndSessionId(
            session.getTenantId(),
            session.getId(),
            pageRequest
        ),
        record -> AttendanceRecordResponse.from(record, session.getSessionDate())
    );
  }

  @Transactional(readOnly = true)
  public StudentAttendanceSummaryResponse getStudentSummary(String studentId) {
    String tenantId = currentActorService.tenantId();
    Student student = studentRepository.findByTenantIdAndId(tenantId, studentId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Student not found"));

    requireStudentSummaryAccess(student);

    List<AttendanceRecord> records = attendanceRecordRepository.findAllByTenantIdAndStudentIdOrderByMarkedAtDesc(
        tenantId,
        studentId
    );
    Map<String, AttendanceSession> sessionById = attendanceSessionRepository.findAllByTenantId(
            tenantId,
            PageRequest.of(0, Math.max(20, records.size()), Sort.by(Sort.Direction.DESC, "sessionDate"))
        ).stream()
        .collect(java.util.stream.Collectors.toMap(AttendanceSession::getId, session -> session, (a, b) -> a));

    long presentCount = records.stream().filter(record -> "PRESENT".equals(record.getStatus())).count();
    long absentCount = records.stream().filter(record -> "ABSENT".equals(record.getStatus())).count();
    long lateCount = records.stream().filter(record -> "LATE".equals(record.getStatus())).count();
    long excusedCount = records.stream().filter(record -> "EXCUSED".equals(record.getStatus())).count();
    long absentLast30Days = attendanceRecordRepository.countByTenantIdAndStudentIdAndStatusSince(
        tenantId,
        studentId,
        "ABSENT",
        LocalDate.now().minusDays(30)
    );

    List<AttendanceRecordResponse> recentRecords = records.stream()
        .limit(20)
        .map(record -> {
          AttendanceSession session = sessionById.get(record.getSessionId());
          return AttendanceRecordResponse.from(record, session == null ? null : session.getSessionDate());
        })
        .toList();

    return new StudentAttendanceSummaryResponse(
        studentId,
        tenantId,
        records.size(),
        presentCount,
        absentCount,
        lateCount,
        excusedCount,
        absentLast30Days,
        recentRecords
    );
  }

  public void checkAbsenceThreshold(String studentId, String tenantId) {
    Student student = studentRepository.findByTenantIdAndId(tenantId, studentId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Student not found"));
    long absenceCount = attendanceRecordRepository.countByTenantIdAndStudentIdAndStatusSince(
        tenantId,
        studentId,
        "ABSENT",
        LocalDate.now().minusDays(30)
    );
    int threshold = attendanceSettingsService.resolveAlertThreshold(tenantId);
    if (absenceCount < threshold) {
      return;
    }

    outboxService.append(
        tenantId,
        "Student",
        studentId,
        "AttendanceAlertTriggered",
        null,
        Map.of(
            "studentId", studentId,
            "tenantId", tenantId,
            "absenceCount", absenceCount,
            "threshold", threshold,
            "periodDays", 30,
            "correlationId", requestAuditContext.correlationId()
        )
    );

    resolveParentRecipientId(student).ifPresent(parentId -> commNotificationClient.sendAttendanceAlert(
        tenantId,
        parentId,
        studentId,
        absenceCount,
        threshold,
        requestAuditContext.correlationId()
    ));
  }

  private AttendanceRecordResponse upsertRecord(AttendanceSession session, AttendanceMarkRequest request) {
    Student student = studentRepository.findByTenantIdAndId(session.getTenantId(), request.studentId())
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Student not found"));
    if (student.getClassGroupId() == null || !student.getClassGroupId().equals(session.getClassGroupId())) {
      throw validationError("studentId", "Student does not belong to the session class group");
    }

    String status = normalizeAttendanceStatus(request.status());
    AttendanceRecord saved = attendanceRecordRepository.findByTenantIdAndSessionIdAndStudentId(
            session.getTenantId(),
            session.getId(),
            request.studentId()
        )
        .map(existing -> {
          existing.updateMark(status, request.reason(), request.mediaId(), currentActorService.subject());
          return attendanceRecordRepository.save(existing);
        })
        .orElseGet(() -> attendanceRecordRepository.save(
            AttendanceRecord.create(
                session.getTenantId(),
                session.getId(),
                request.studentId(),
                status,
                request.reason(),
                request.mediaId(),
                currentActorService.subject()
            )
        ));
    return AttendanceRecordResponse.from(saved, session.getSessionDate());
  }

  private AttendanceSession requireTeacherOwnedSession(String sessionId) {
    AttendanceSession session = attendanceSessionRepository.findByTenantIdAndId(currentActorService.tenantId(), sessionId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Attendance session not found"));
    if (!session.getTeacherId().equals(currentActorService.subject())) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
    }
    return session;
  }

  private AttendanceSession requireReadableSession(String sessionId) {
    AttendanceSession session = attendanceSessionRepository.findByTenantIdAndId(currentActorService.tenantId(), sessionId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Attendance session not found"));
    if (currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION")) {
      return session;
    }
    if (currentActorService.hasRole("TEACHER") && session.getTeacherId().equals(currentActorService.subject())) {
      return session;
    }
    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  private void requireStudentSummaryAccess(Student student) {
    if (currentActorService.hasAnyRole("SCHOOL_ADMIN", "DIRECTION")) {
      return;
    }

    if (currentActorService.hasRole("TEACHER")
        && student.getClassGroupId() != null
        && attendanceSessionRepository.existsByTenantIdAndTeacherIdAndClassGroupId(
            currentActorService.tenantId(),
            currentActorService.subject(),
            student.getClassGroupId()
        )) {
      return;
    }

    if (currentActorService.hasRole("PARENT") && canParentAccessStudent(student)) {
      return;
    }

    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  private boolean canParentAccessStudent(Student student) {
    if (student.getAdmissionId() == null) {
      return false;
    }
    return resolveParentRecipientId(student)
        .filter(parentId -> parentId.equals(currentActorService.subject()))
        .isPresent();
  }

  private java.util.Optional<String> resolveParentRecipientId(Student student) {
    if (student.getAdmissionId() == null) {
      return java.util.Optional.empty();
    }
    return admissionApplicationRepository.findByTenantIdAndId(student.getTenantId(), student.getAdmissionId())
        .map(AdmissionApplication::getParentId);
  }

  private String normalizeAttendanceStatus(String status) {
    String normalized = status == null ? null : status.trim().toUpperCase(Locale.ROOT);
    if (normalized == null || normalized.isBlank() || !ALLOWED_STATUSES.contains(normalized)) {
      throw validationError("status", "Unsupported attendance status");
    }
    return normalized;
  }

  private PageRequest pageRequest(int page, int size) {
    return pageRequest(
        page,
        size,
        Sort.by(Sort.Direction.DESC, "sessionDate").and(Sort.by("createdAt").descending())
    );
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

  private Map<String, Object> sessionSnapshot(AttendanceSession session) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", session.getId());
    snapshot.put("tenantId", session.getTenantId());
    snapshot.put("classGroupId", session.getClassGroupId());
    snapshot.put("subjectId", session.getSubjectId());
    snapshot.put("teacherId", session.getTeacherId());
    snapshot.put("sessionDate", session.getSessionDate());
    snapshot.put("startTime", session.getStartTime());
    snapshot.put("endTime", session.getEndTime());
    snapshot.put("status", session.getStatus());
    snapshot.put("createdAt", session.getCreatedAt());
    return snapshot;
  }
}
