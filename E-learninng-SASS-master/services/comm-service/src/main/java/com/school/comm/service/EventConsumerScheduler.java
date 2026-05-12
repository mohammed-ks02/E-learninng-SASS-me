package com.school.comm.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EventConsumerScheduler {
  private static final Logger LOG = LoggerFactory.getLogger(EventConsumerScheduler.class);

  @Scheduled(fixedDelay = 5000)
  @Transactional
  public void processOutboxEvents() {
    // TODO Sprint 2+: Remplacer ce polling vide par de vrais consumers Kafka
    // Les services appellent directement /internal/notifications pour l'instant
    // L'outbox pattern est en place côté producteurs, prêt pour Kafka
    LOG.debug("Event consumer scheduler running (Kafka not yet implemented)");
  }
}
