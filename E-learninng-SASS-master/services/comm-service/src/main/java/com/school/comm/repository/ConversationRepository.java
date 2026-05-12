package com.school.comm.repository;

import com.school.comm.domain.Conversation;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationRepository extends JpaRepository<Conversation, String> {
  Optional<Conversation> findByTenantIdAndId(String tenantId, String id);

  Optional<Conversation> findByTenantIdAndParentIdAndTeacherIdAndStudentId(
      String tenantId,
      String parentId,
      String teacherId,
      String studentId
  );

  Page<Conversation> findAllByTenantId(String tenantId, Pageable pageable);

  Page<Conversation> findAllByTenantIdAndParentId(String tenantId, String parentId, Pageable pageable);

  Page<Conversation> findAllByTenantIdAndTeacherId(String tenantId, String teacherId, Pageable pageable);
}
