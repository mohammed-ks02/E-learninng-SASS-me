package com.school.comm.repository;

import com.school.comm.domain.Notification;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, String> {
  Optional<Notification> findByTenantIdAndId(String tenantId, String id);

  Page<Notification> findAllByTenantId(String tenantId, Pageable pageable);

  Page<Notification> findAllByTenantIdAndRecipientId(String tenantId, String recipientId, Pageable pageable);

  @Modifying
  @Query("""
      update Notification n
         set n.readAt = :readAt
       where n.tenantId = :tenantId
         and n.recipientId = :recipientId
         and n.readAt is null
      """)
  int markAllRead(
      @Param("tenantId") String tenantId,
      @Param("recipientId") String recipientId,
      @Param("readAt") Instant readAt
  );
}
