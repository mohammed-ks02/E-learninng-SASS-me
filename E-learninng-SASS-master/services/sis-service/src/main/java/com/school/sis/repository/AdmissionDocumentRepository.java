package com.school.sis.repository;

import com.school.sis.domain.AdmissionDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdmissionDocumentRepository extends JpaRepository<AdmissionDocument, String> {
  Page<AdmissionDocument> findAllByTenantIdAndAdmissionId(String tenantId, String admissionId, Pageable pageable);
}
