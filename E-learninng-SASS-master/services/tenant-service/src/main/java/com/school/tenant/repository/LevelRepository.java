package com.school.tenant.repository;

import com.school.tenant.domain.Level;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LevelRepository extends JpaRepository<Level, String> {
  Page<Level> findAllByTenantIdAndAcademicYearId(String tenantId, String academicYearId, Pageable pageable);

  Optional<Level> findByTenantIdAndId(String tenantId, String id);
}
