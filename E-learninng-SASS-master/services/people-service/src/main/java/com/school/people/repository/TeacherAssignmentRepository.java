package com.school.people.repository;

import com.school.people.domain.TeacherAssignment;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, String> {
  Page<TeacherAssignment> findAllByTenantIdAndTeacherId(String tenantId, String teacherId, Pageable pageable);

  Optional<TeacherAssignment> findByTenantIdAndId(String tenantId, String id);

  boolean existsByTenantIdAndTeacherIdAndClassGroupIdAndSubjectIdAndAcademicYearId(
      String tenantId,
      String teacherId,
      String classGroupId,
      String subjectId,
      String academicYearId
  );
}
