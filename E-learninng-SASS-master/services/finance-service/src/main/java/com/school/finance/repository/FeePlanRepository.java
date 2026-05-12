package com.school.finance.repository;

import com.school.finance.domain.FeePlan;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeePlanRepository extends JpaRepository<FeePlan, String> {
  Optional<FeePlan> findByTenantIdAndId(String tenantId, String id);

  Page<FeePlan> findAllByTenantId(String tenantId, Pageable pageable);

  Page<FeePlan> findAllByTenantIdAndAcademicYearId(String tenantId, String academicYearId, Pageable pageable);
}
