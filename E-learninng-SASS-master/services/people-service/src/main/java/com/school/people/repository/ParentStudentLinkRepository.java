package com.school.people.repository;

import com.school.people.domain.ParentStudentLink;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParentStudentLinkRepository extends JpaRepository<ParentStudentLink, String> {
  Page<ParentStudentLink> findAllByTenantIdAndParentId(String tenantId, String parentId, Pageable pageable);

  List<ParentStudentLink> findAllByTenantIdAndParentIdOrderByCreatedAtAsc(String tenantId, String parentId);

  boolean existsByTenantIdAndParentIdAndStudentId(String tenantId, String parentId, String studentId);

  Optional<ParentStudentLink> findByTenantIdAndParentIdAndStudentId(String tenantId, String parentId, String studentId);
}
