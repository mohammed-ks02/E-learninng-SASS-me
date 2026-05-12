package com.school.tenant.repository;

import com.school.tenant.domain.Subject;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectRepository extends JpaRepository<Subject, String> {
  Page<Subject> findAllByTenantIdAndAcademicYearId(String tenantId, String academicYearId, Pageable pageable);

  Optional<Subject> findByTenantIdAndId(String tenantId, String id);
}
