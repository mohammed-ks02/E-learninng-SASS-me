package com.school.tenant.repository;

import com.school.tenant.domain.Tenant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRepository extends JpaRepository<Tenant, String> {
  Optional<Tenant> findByIdAndStatus(String id, String status);

  Optional<Tenant> findBySlug(String slug);
}
