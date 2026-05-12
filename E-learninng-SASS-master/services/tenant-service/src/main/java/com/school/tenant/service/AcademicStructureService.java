package com.school.tenant.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.tenant.api.AcademicYearResponse;
import com.school.tenant.api.ClassGroupResponse;
import com.school.tenant.api.CreateAcademicYearRequest;
import com.school.tenant.api.CreateClassGroupRequest;
import com.school.tenant.api.CreateLevelRequest;
import com.school.tenant.api.CreateSubjectRequest;
import com.school.tenant.api.LevelResponse;
import com.school.tenant.api.SubjectResponse;
import com.school.tenant.domain.AcademicYear;
import com.school.tenant.domain.ClassGroup;
import com.school.tenant.domain.Level;
import com.school.tenant.domain.Subject;
import com.school.tenant.domain.Tenant;
import com.school.tenant.repository.AcademicYearRepository;
import com.school.tenant.repository.ClassGroupRepository;
import com.school.tenant.repository.LevelRepository;
import com.school.tenant.repository.SubjectRepository;
import com.school.tenant.repository.TenantRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AcademicStructureService {
  private final TenantRepository tenantRepository;
  private final AcademicYearRepository academicYearRepository;
  private final LevelRepository levelRepository;
  private final ClassGroupRepository classGroupRepository;
  private final SubjectRepository subjectRepository;
  private final OutboxService outboxService;

  public AcademicStructureService(
      TenantRepository tenantRepository,
      AcademicYearRepository academicYearRepository,
      LevelRepository levelRepository,
      ClassGroupRepository classGroupRepository,
      SubjectRepository subjectRepository,
      OutboxService outboxService
  ) {
    this.tenantRepository = tenantRepository;
    this.academicYearRepository = academicYearRepository;
    this.levelRepository = levelRepository;
    this.classGroupRepository = classGroupRepository;
    this.subjectRepository = subjectRepository;
    this.outboxService = outboxService;
  }

  @Transactional(readOnly = true)
  public PageResult<AcademicYearResponse> listAcademicYears(String tenantId, int page, int size) {
    requireTenant(tenantId);
    return PageResult.from(
        academicYearRepository.findAllByTenantId(
            tenantId,
            pageRequest(page, size, Sort.by(Sort.Direction.ASC, "startDate"))
        ),
        AcademicYearResponse::from
    );
  }

  @Transactional
  public AcademicYearResponse createAcademicYear(String tenantId, CreateAcademicYearRequest request) {
    requireTenant(tenantId);
    validateAcademicYearDates(request);
    if (request.active()) {
      academicYearRepository.deactivateActiveByTenantId(tenantId);
    }

    AcademicYear saved = academicYearRepository.save(
        AcademicYear.create(
            tenantId,
            request.name(),
            request.startDate(),
            request.endDate(),
            request.active()
        )
    );
    outboxService.append(
        tenantId,
        "AcademicYear",
        saved.getId(),
        "ACADEMIC_YEAR_CREATED",
        null,
        academicYearSnapshot(saved)
    );
    return AcademicYearResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<LevelResponse> listLevels(String tenantId, String academicYearId, int page, int size) {
    requireAcademicYear(tenantId, academicYearId);
    return PageResult.from(
        levelRepository.findAllByTenantIdAndAcademicYearId(
            tenantId,
            academicYearId,
            pageRequest(page, size, Sort.by(Sort.Direction.ASC, "orderIndex").and(Sort.by(Sort.Direction.ASC, "name")))
        ),
        LevelResponse::from
    );
  }

  @Transactional
  public LevelResponse createLevel(String tenantId, String academicYearId, CreateLevelRequest request) {
    requireAcademicYear(tenantId, academicYearId);
    Level saved = levelRepository.save(Level.create(tenantId, academicYearId, request.name(), request.orderIndex()));
    outboxService.append(
        tenantId,
        "Level",
        saved.getId(),
        "LEVEL_CREATED",
        null,
        levelSnapshot(saved)
    );
    return LevelResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<ClassGroupResponse> listClassGroups(String tenantId, String levelId, int page, int size) {
    requireLevel(tenantId, levelId);
    return PageResult.from(
        classGroupRepository.findAllByTenantIdAndLevelId(
            tenantId,
            levelId,
            pageRequest(page, size, Sort.by(Sort.Direction.ASC, "name"))
        ),
        ClassGroupResponse::from
    );
  }

  @Transactional
  public ClassGroupResponse createClassGroup(String tenantId, String levelId, CreateClassGroupRequest request) {
    requireLevel(tenantId, levelId);
    ClassGroup saved = classGroupRepository.save(
        ClassGroup.create(tenantId, levelId, request.name(), request.capacity(), request.room())
    );
    outboxService.append(
        tenantId,
        "ClassGroup",
        saved.getId(),
        "CLASS_GROUP_CREATED",
        null,
        classGroupSnapshot(saved)
    );
    return ClassGroupResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<SubjectResponse> listSubjects(String tenantId, String academicYearId, int page, int size) {
    requireAcademicYear(tenantId, academicYearId);
    return PageResult.from(
        subjectRepository.findAllByTenantIdAndAcademicYearId(
            tenantId,
            academicYearId,
            pageRequest(page, size, Sort.by(Sort.Direction.ASC, "name"))
        ),
        SubjectResponse::from
    );
  }

  @Transactional
  public SubjectResponse createSubject(String tenantId, String academicYearId, CreateSubjectRequest request) {
    requireAcademicYear(tenantId, academicYearId);
    Subject saved = subjectRepository.save(
        Subject.create(tenantId, academicYearId, request.name(), request.code(), request.coefficient())
    );
    outboxService.append(
        tenantId,
        "Subject",
        saved.getId(),
        "SUBJECT_CREATED",
        null,
        subjectSnapshot(saved)
    );
    return SubjectResponse.from(saved);
  }

  private Tenant requireTenant(String tenantId) {
    return tenantRepository.findById(tenantId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Tenant not found"));
  }

  private AcademicYear requireAcademicYear(String tenantId, String academicYearId) {
    requireTenant(tenantId);
    return academicYearRepository.findByTenantIdAndId(tenantId, academicYearId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Academic year not found"));
  }

  private Level requireLevel(String tenantId, String levelId) {
    requireTenant(tenantId);
    return levelRepository.findByTenantIdAndId(tenantId, levelId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Level not found"));
  }

  private void validateAcademicYearDates(CreateAcademicYearRequest request) {
    if (!request.endDate().isAfter(request.startDate())) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "endDate must be after startDate",
          List.of(ValidationError.of("endDate", "endDate must be after startDate"))
      );
    }
  }

  private PageRequest pageRequest(int page, int size, Sort sort) {
    if (page < 0) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "page must be >= 0",
          List.of(ValidationError.of("page", "page must be >= 0"))
      );
    }
    if (size <= 0) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "size must be greater than 0",
          List.of(ValidationError.of("size", "size must be greater than 0"))
      );
    }
    if (size > 100) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "Max page size is 100",
          List.of(ValidationError.of("size", "Max page size is 100"))
      );
    }
    return PageRequest.of(page, size, sort);
  }

  private Map<String, Object> academicYearSnapshot(AcademicYear academicYear) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", academicYear.getId());
    snapshot.put("tenantId", academicYear.getTenantId());
    snapshot.put("name", academicYear.getName());
    snapshot.put("startDate", academicYear.getStartDate());
    snapshot.put("endDate", academicYear.getEndDate());
    snapshot.put("active", academicYear.isActive());
    snapshot.put("createdAt", academicYear.getCreatedAt());
    return snapshot;
  }

  private Map<String, Object> levelSnapshot(Level level) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", level.getId());
    snapshot.put("tenantId", level.getTenantId());
    snapshot.put("academicYearId", level.getAcademicYearId());
    snapshot.put("name", level.getName());
    snapshot.put("orderIndex", level.getOrderIndex());
    snapshot.put("createdAt", level.getCreatedAt());
    return snapshot;
  }

  private Map<String, Object> classGroupSnapshot(ClassGroup classGroup) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", classGroup.getId());
    snapshot.put("tenantId", classGroup.getTenantId());
    snapshot.put("levelId", classGroup.getLevelId());
    snapshot.put("name", classGroup.getName());
    snapshot.put("capacity", classGroup.getCapacity());
    snapshot.put("room", classGroup.getRoom());
    snapshot.put("createdAt", classGroup.getCreatedAt());
    return snapshot;
  }

  private Map<String, Object> subjectSnapshot(Subject subject) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", subject.getId());
    snapshot.put("tenantId", subject.getTenantId());
    snapshot.put("academicYearId", subject.getAcademicYearId());
    snapshot.put("name", subject.getName());
    snapshot.put("code", subject.getCode());
    snapshot.put("coefficient", subject.getCoefficient());
    snapshot.put("createdAt", subject.getCreatedAt());
    return snapshot;
  }
}
