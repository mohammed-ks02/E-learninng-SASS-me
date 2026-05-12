package com.school.audit.repository;

import com.school.audit.domain.AuditLog;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditLogRepository extends JpaRepository<AuditLog, String>, JpaSpecificationExecutor<AuditLog> {
  Optional<AuditLog> findByDedupeKey(String dedupeKey);
}
