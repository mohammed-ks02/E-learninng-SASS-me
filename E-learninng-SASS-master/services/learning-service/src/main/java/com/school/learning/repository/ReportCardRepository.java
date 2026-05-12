package com.school.learning.repository;

import com.school.learning.domain.ReportCard;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportCardRepository extends JpaRepository<ReportCard, String> {
  Optional<ReportCard> findByTenantIdAndId(String tenantId, String id);

  Page<ReportCard> findAllByTenantIdAndStudentId(String tenantId, String studentId, Pageable pageable);

  Page<ReportCard> findAllByTenantIdAndStudentIdIn(String tenantId, Collection<String> studentIds, Pageable pageable);

  Page<ReportCard> findAllByTenantId(String tenantId, Pageable pageable);
}
