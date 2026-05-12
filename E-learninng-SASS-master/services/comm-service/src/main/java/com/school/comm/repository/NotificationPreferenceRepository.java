package com.school.comm.repository;

import com.school.comm.domain.NotificationPreference;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, String> {
  List<NotificationPreference> findAllByTenantIdAndUserIdOrderByEventTypeAsc(String tenantId, String userId);

  Page<NotificationPreference> findAllByTenantIdAndUserId(String tenantId, String userId, Pageable pageable);

  Optional<NotificationPreference> findByTenantIdAndUserIdAndEventType(
      String tenantId,
      String userId,
      String eventType
  );
}
