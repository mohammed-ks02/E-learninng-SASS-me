package com.school.learning.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.learning.api.CreateTimetableSlotRequest;
import com.school.learning.api.TimetableSlotResponse;
import com.school.learning.domain.TimetableSlot;
import com.school.learning.repository.TimetableSlotRepository;
import com.school.web.AuditClient;
import com.school.web.AuditEntry;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TimetableService {
  private final TimetableSlotRepository timetableSlotRepository;
  private final CurrentActorService currentActorService;
  private final OutboxService outboxService;
  private final AuditClient auditClient;
  private final RequestAuditContext requestAuditContext;

  public TimetableService(
      TimetableSlotRepository timetableSlotRepository,
      CurrentActorService currentActorService,
      OutboxService outboxService,
      AuditClient auditClient,
      RequestAuditContext requestAuditContext
  ) {
    this.timetableSlotRepository = timetableSlotRepository;
    this.currentActorService = currentActorService;
    this.outboxService = outboxService;
    this.auditClient = auditClient;
    this.requestAuditContext = requestAuditContext;
  }

  @Transactional
  public TimetableSlotResponse createSlot(CreateTimetableSlotRequest request) {
    String tenantId = currentActorService.tenantId();
    String normalizedDay = TimetableSlot.normalizeDayOfWeek(request.dayOfWeek());
    LocalTime startTime = request.startTime();
    LocalTime endTime = request.endTime();
    if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
      throw validationError("startTime", "startTime must be before endTime");
    }

    checkConflicts(
        tenantId,
        normalizeId(request.classGroupId(), "classGroupId"),
        normalizeId(request.teacherId(), "teacherId"),
        normalizedDay,
        startTime,
        endTime,
        trimToNull(request.room())
    );

    TimetableSlot slot = timetableSlotRepository.save(
        TimetableSlot.create(
            tenantId,
            normalizeId(request.academicYearId(), "academicYearId"),
            normalizeId(request.classGroupId(), "classGroupId"),
            normalizeId(request.subjectId(), "subjectId"),
            normalizeId(request.teacherId(), "teacherId"),
            normalizedDay,
            startTime,
            endTime,
            request.room()
        )
    );

    Map<String, Object> after = slotSnapshot(slot);
    outboxService.append(tenantId, "TimetableSlot", slot.getId(), "TimetableSlotCreated", null, after);
    auditClient.record(new AuditEntry(
        tenantId,
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "TIMETABLE_SLOT_CREATED",
        "TimetableSlot",
        slot.getId(),
        null,
        after,
        requestAuditContext.correlationId(),
        null
    ));
    return TimetableSlotResponse.from(slot);
  }

  @Transactional(readOnly = true)
  public PageResult<TimetableSlotResponse> listSlots(
      String classGroupId,
      String weekDay,
      String teacherId,
      int page,
      int size
  ) {
    String tenantId = currentActorService.tenantId();
    String normalizedTeacherId = trimToNull(teacherId);
    String normalizedClassGroupId = trimToNull(classGroupId);

    if (normalizedTeacherId == null && normalizedClassGroupId == null) {
      throw validationError("filter", "Either teacherId or classGroupId must be provided");
    }

    if (normalizedTeacherId != null) {
      if (currentActorService.hasRole("TEACHER") && !currentActorService.subject().equals(normalizedTeacherId)) {
        throw new DomainException(ErrorCode.FORBIDDEN, "Teacher can only access own slots");
      }
      Page<TimetableSlot> result = timetableSlotRepository.findAllByTenantIdAndTeacherId(
          tenantId,
          normalizedTeacherId,
          pageRequest(page, size, Sort.by(Sort.Direction.ASC, "dayOfWeek", "startTime"))
      );
      return PageResult.from(result, TimetableSlotResponse::from);
    }

    String normalizedDay = normalizeDay(weekDay, "weekDay");
    Page<TimetableSlot> result = timetableSlotRepository.findAllByTenantIdAndClassGroupIdAndDayOfWeek(
        tenantId,
        normalizedClassGroupId,
        normalizedDay,
        pageRequest(page, size, Sort.by(Sort.Direction.ASC, "startTime"))
    );
    return PageResult.from(result, TimetableSlotResponse::from);
  }

  @Transactional
  public void deleteSlot(String slotId) {
    TimetableSlot slot = timetableSlotRepository.findByTenantIdAndId(
        currentActorService.tenantId(),
        normalizeId(slotId, "slotId")
    ).orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Timetable slot not found"));

    Map<String, Object> before = slotSnapshot(slot);
    timetableSlotRepository.delete(slot);
    outboxService.append(slot.getTenantId(), "TimetableSlot", slot.getId(), "TimetableSlotDeleted", before, null);
    auditClient.record(new AuditEntry(
        slot.getTenantId(),
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        "TIMETABLE_SLOT_DELETED",
        "TimetableSlot",
        slot.getId(),
        before,
        null,
        requestAuditContext.correlationId(),
        null
    ));
  }

  private void checkConflicts(
      String tenantId,
      String classGroupId,
      String teacherId,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String room
  ) {
    if (timetableSlotRepository.countByTenantIdAndTeacherIdAndDayOfWeekAndEndTimeGreaterThanAndStartTimeLessThan(
        tenantId,
        teacherId,
        dayOfWeek,
        startTime,
        endTime
    ) > 0) {
      throw new DomainException(ErrorCode.CONFLICT, "Teacher conflict");
    }
    if (timetableSlotRepository.countByTenantIdAndClassGroupIdAndDayOfWeekAndEndTimeGreaterThanAndStartTimeLessThan(
        tenantId,
        classGroupId,
        dayOfWeek,
        startTime,
        endTime
    ) > 0) {
      throw new DomainException(ErrorCode.CONFLICT, "Class conflict");
    }
    if (room != null && timetableSlotRepository.countByTenantIdAndRoomAndDayOfWeekAndEndTimeGreaterThanAndStartTimeLessThan(
        tenantId,
        room,
        dayOfWeek,
        startTime,
        endTime
    ) > 0) {
      throw new DomainException(ErrorCode.CONFLICT, "Room conflict");
    }
  }

  private Map<String, Object> slotSnapshot(TimetableSlot slot) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", slot.getId());
    snapshot.put("tenantId", slot.getTenantId());
    snapshot.put("academicYearId", slot.getAcademicYearId());
    snapshot.put("classGroupId", slot.getClassGroupId());
    snapshot.put("subjectId", slot.getSubjectId());
    snapshot.put("teacherId", slot.getTeacherId());
    snapshot.put("dayOfWeek", slot.getDayOfWeek());
    snapshot.put("startTime", slot.getStartTime());
    snapshot.put("endTime", slot.getEndTime());
    snapshot.put("room", slot.getRoom());
    snapshot.put("createdAt", slot.getCreatedAt());
    return snapshot;
  }

  private String normalizeId(String value, String field) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw validationError(field, field + " is required");
    }
    return normalized;
  }

  private String normalizeDay(String value, String field) {
    try {
      return TimetableSlot.normalizeDayOfWeek(value);
    } catch (IllegalArgumentException ex) {
      throw validationError(field, ex.getMessage());
    }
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
