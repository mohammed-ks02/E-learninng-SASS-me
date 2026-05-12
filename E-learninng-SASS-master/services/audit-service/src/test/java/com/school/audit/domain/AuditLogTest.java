package com.school.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AuditLogTest {

  @Test
  void dedupeKeyIgnoresTransportSpecificFields() {
    AuditLog syncLog = AuditLog.create(
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        "{\"status\":\"OPEN\"}",
        "{\"status\":\"PAID\"}",
        "01ARZ3NDEKTSV4RRFFQ69G5FC0",
        "127.0.0.1",
        "finance-service"
    );
    AuditLog kafkaLog = AuditLog.create(
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        "{\"status\":\"OPEN\"}",
        "{\"status\":\"PAID\"}",
        "01ARZ3NDEKTSV4RRFFQ69G5FC0",
        null,
        "finance-events"
    );

    assertThat(kafkaLog.getDedupeKey()).isEqualTo(syncLog.getDedupeKey());
  }

  @Test
  void dedupeKeyChangesWhenAuditPayloadChanges() {
    AuditLog original = AuditLog.create(
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        "{\"status\":\"OPEN\"}",
        "{\"status\":\"PAID\"}",
        "01ARZ3NDEKTSV4RRFFQ69G5FC0",
        null,
        "finance-service"
    );
    AuditLog changed = AuditLog.create(
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        "{\"status\":\"OPEN\"}",
        "{\"status\":\"REFUNDED\"}",
        "01ARZ3NDEKTSV4RRFFQ69G5FC0",
        null,
        "finance-service"
    );

    assertThat(changed.getDedupeKey()).isNotEqualTo(original.getDedupeKey());
  }

  @Test
  void createRejectsMissingTenantId() {
    assertThatThrownBy(() -> AuditLog.create(
        " ",
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        null,
        null,
        "01ARZ3NDEKTSV4RRFFQ69G5FC0",
        null,
        "finance-service"
    )).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("tenantId is required");
  }
}
