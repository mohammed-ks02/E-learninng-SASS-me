package com.school.tenant.repository;

import com.school.tenant.domain.AcademicYear;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, String> {
  Page<AcademicYear> findAllByTenantId(String tenantId, Pageable pageable);

  Optional<AcademicYear> findByTenantIdAndActive(String tenantId, boolean active);

  Optional<AcademicYear> findByTenantIdAndId(String tenantId, String id);

  @Modifying
  @Query("update AcademicYear a set a.active = false where a.tenantId = :tenantId and a.active = true")
  int deactivateActiveByTenantId(String tenantId);
}
