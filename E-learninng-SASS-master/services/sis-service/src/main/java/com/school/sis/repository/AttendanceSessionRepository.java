package com.school.sis.repository;

import com.school.sis.domain.AttendanceSession;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceSessionRepository extends JpaRepository<AttendanceSession, String> {
  Optional<AttendanceSession> findByTenantIdAndId(String tenantId, String id);

  Page<AttendanceSession> findAllByTenantId(String tenantId, Pageable pageable);

  Page<AttendanceSession> findAllByTenantIdAndClassGroupId(String tenantId, String classGroupId, Pageable pageable);

  Page<AttendanceSession> findAllByTenantIdAndSessionDate(String tenantId, LocalDate sessionDate, Pageable pageable);

  Page<AttendanceSession> findAllByTenantIdAndClassGroupIdAndSessionDate(
      String tenantId,
      String classGroupId,
      LocalDate sessionDate,
      Pageable pageable
  );

  Page<AttendanceSession> findAllByTenantIdAndTeacherId(String tenantId, String teacherId, Pageable pageable);

  Page<AttendanceSession> findAllByTenantIdAndTeacherIdAndClassGroupId(
      String tenantId,
      String teacherId,
      String classGroupId,
      Pageable pageable
  );

  Page<AttendanceSession> findAllByTenantIdAndTeacherIdAndSessionDate(
      String tenantId,
      String teacherId,
      LocalDate sessionDate,
      Pageable pageable
  );

  Page<AttendanceSession> findAllByTenantIdAndTeacherIdAndClassGroupIdAndSessionDate(
      String tenantId,
      String teacherId,
      String classGroupId,
      LocalDate sessionDate,
      Pageable pageable
  );

  boolean existsByTenantIdAndTeacherIdAndClassGroupId(String tenantId, String teacherId, String classGroupId);
}
