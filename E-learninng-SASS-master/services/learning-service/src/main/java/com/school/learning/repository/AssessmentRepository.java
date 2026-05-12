package com.school.learning.repository;

import com.school.learning.domain.Assessment;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentRepository extends JpaRepository<Assessment, String> {
  Optional<Assessment> findByTenantIdAndId(String tenantId, String id);

  Page<Assessment> findAllByTenantIdAndClassGroupId(String tenantId, String classGroupId, Pageable pageable);

  Page<Assessment> findAllByTenantIdAndClassGroupIdAndTeacherId(
      String tenantId,
      String classGroupId,
      String teacherId,
      Pageable pageable
  );
}
