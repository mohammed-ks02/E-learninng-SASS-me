package com.school.sis.repository;

import com.school.sis.domain.AttendanceRecord;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, String> {
  Optional<AttendanceRecord> findByTenantIdAndSessionIdAndStudentId(String tenantId, String sessionId, String studentId);

  Page<AttendanceRecord> findAllByTenantIdAndSessionId(String tenantId, String sessionId, Pageable pageable);

  List<AttendanceRecord> findAllByTenantIdAndStudentIdOrderByMarkedAtDesc(String tenantId, String studentId);

  @Query(
      value = """
          SELECT COUNT(*)
          FROM attendance_record ar
          JOIN attendance_session s
            ON s.id = ar.session_id
           AND s.tenant_id = ar.tenant_id
          WHERE ar.tenant_id = :tenantId
            AND ar.student_id = :studentId
            AND ar.status = :status
            AND s.session_date >= :fromDate
          """,
      nativeQuery = true
  )
  long countByTenantIdAndStudentIdAndStatusSince(
      @Param("tenantId") String tenantId,
      @Param("studentId") String studentId,
      @Param("status") String status,
      @Param("fromDate") LocalDate fromDate
  );
}
