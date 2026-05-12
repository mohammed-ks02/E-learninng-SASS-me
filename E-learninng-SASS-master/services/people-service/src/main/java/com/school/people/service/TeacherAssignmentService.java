package com.school.people.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.people.api.CreateTeacherAssignmentRequest;
import com.school.people.api.TeacherAssignmentResponse;
import com.school.people.domain.Profile;
import com.school.people.domain.TeacherAssignment;
import com.school.people.repository.TeacherAssignmentRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherAssignmentService {
  private final TeacherAssignmentRepository teacherAssignmentRepository;
  private final CurrentActorService currentActorService;
  private final ProfileAccessService profileAccessService;
  private final ProfileService profileService;
  private final OutboxService outboxService;

  public TeacherAssignmentService(
      TeacherAssignmentRepository teacherAssignmentRepository,
      CurrentActorService currentActorService,
      ProfileAccessService profileAccessService,
      ProfileService profileService,
      OutboxService outboxService
  ) {
    this.teacherAssignmentRepository = teacherAssignmentRepository;
    this.currentActorService = currentActorService;
    this.profileAccessService = profileAccessService;
    this.profileService = profileService;
    this.outboxService = outboxService;
  }

  @Transactional
  public TeacherAssignmentResponse assignTeacher(String teacherId, CreateTeacherAssignmentRequest request) {
    String tenantId = currentActorService.tenantId();
    Profile teacher = profileService.requireProfile(teacherId);
    if (!"TEACHER".equals(teacher.getRole())) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "Profile is not a teacher");
    }

    if (teacherAssignmentRepository.existsByTenantIdAndTeacherIdAndClassGroupIdAndSubjectIdAndAcademicYearId(
        tenantId,
        teacherId,
        request.classGroupId(),
        request.subjectId(),
        request.academicYearId()
    )) {
      throw new DomainException(ErrorCode.CONFLICT, "Teacher assignment already exists");
    }

    TeacherAssignment saved = teacherAssignmentRepository.save(
        TeacherAssignment.create(
            tenantId,
            teacherId,
            request.classGroupId(),
            request.subjectId(),
            request.academicYearId()
        )
    );
    outboxService.append(
        tenantId,
        "TeacherAssignment",
        saved.getId(),
        "TEACHER_ASSIGNED",
        null,
        assignmentSnapshot(saved)
    );
    return TeacherAssignmentResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<TeacherAssignmentResponse> listAssignments(String teacherId, int page, int size) {
    profileService.requireProfile(teacherId);
    profileAccessService.requireTeacherSelfOrAdmin(teacherId);
    return PageResult.from(
        teacherAssignmentRepository.findAllByTenantIdAndTeacherId(
            currentActorService.tenantId(),
            teacherId,
            pageRequest(page, size)
        ),
        TeacherAssignmentResponse::from
    );
  }

  @Transactional
  public void deleteAssignment(String teacherId, String assignmentId) {
    profileService.requireProfile(teacherId);
    TeacherAssignment assignment = teacherAssignmentRepository.findByTenantIdAndId(currentActorService.tenantId(), assignmentId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Assignment not found"));
    if (!assignment.getTeacherId().equals(teacherId)) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Assignment not found");
    }
    teacherAssignmentRepository.delete(assignment);
  }

  private Map<String, Object> assignmentSnapshot(TeacherAssignment assignment) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", assignment.getId());
    snapshot.put("tenantId", assignment.getTenantId());
    snapshot.put("teacherId", assignment.getTeacherId());
    snapshot.put("classGroupId", assignment.getClassGroupId());
    snapshot.put("subjectId", assignment.getSubjectId());
    snapshot.put("academicYearId", assignment.getAcademicYearId());
    snapshot.put("createdAt", assignment.getCreatedAt());
    return snapshot;
  }

  private PageRequest pageRequest(int page, int size) {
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
    return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt"));
  }
}
