package com.school.comm.repository;

import com.school.comm.domain.Message;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, String> {
  Optional<Message> findByTenantIdAndConversationIdAndId(String tenantId, String conversationId, String id);

  Page<Message> findAllByTenantIdAndConversationId(String tenantId, String conversationId, Pageable pageable);
}
