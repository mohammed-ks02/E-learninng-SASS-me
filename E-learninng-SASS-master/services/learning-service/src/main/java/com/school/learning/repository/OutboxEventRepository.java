package com.school.learning.repository;

import com.school.contracts.outbox.OutboxEvent;
import java.util.List;

public interface OutboxEventRepository extends com.school.web.OutboxEventRepository {
  List<OutboxEvent> findAllByTenantIdOrderByCreatedAtAsc(String tenantId);
}
