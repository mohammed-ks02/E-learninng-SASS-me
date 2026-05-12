package com.school.web;

import com.school.contracts.outbox.OutboxEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {
  List<OutboxEvent> findTop100ByStatusOrderByCreatedAtAsc(String status);
}
