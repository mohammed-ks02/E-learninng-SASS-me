package com.school.tenant.repository;

import com.school.tenant.domain.ClassGroup;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassGroupRepository extends JpaRepository<ClassGroup, String> {
  Page<ClassGroup> findAllByTenantIdAndLevelId(String tenantId, String levelId, Pageable pageable);

  Optional<ClassGroup> findByTenantIdAndId(String tenantId, String id);
}
