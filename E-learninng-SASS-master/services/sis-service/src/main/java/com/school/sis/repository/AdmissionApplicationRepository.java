package com.school.sis.repository;

import com.school.sis.domain.AdmissionApplication;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdmissionApplicationRepository extends JpaRepository<AdmissionApplication, String> {
  Optional<AdmissionApplication> findByTenantIdAndId(String tenantId, String id);

  Page<AdmissionApplication> findAllByTenantId(String tenantId, Pageable pageable);

  Page<AdmissionApplication> findAllByTenantIdAndStatus(String tenantId, String status, Pageable pageable);
}
