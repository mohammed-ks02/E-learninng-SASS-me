package com.school.contracts.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

class OutboxPayloadContractTest {

  @Test
  void payloadSerializesRequiredContractFieldsUsingCamelCase() throws Exception {
    ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    OutboxPayload payload = OutboxPayload.of(
        "TENANT_CREATED",
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "01ARZ3NDEKTSV4RRFFQ69G5FAW",
        "SCHOOL_ADMIN",
        "01ARZ3NDEKTSV4RRFFQ69G5FAX",
        "Tenant",
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        null,
        java.util.Map.of("status", "ACTIVE")
    );

    JsonNode json = objectMapper.readTree(objectMapper.writeValueAsBytes(payload));

    assertThat(json.path("eventId").asText()).hasSize(26);
    assertThat(json.path("eventType").asText()).isEqualTo("TENANT_CREATED");
    assertThat(json.path("schemaVersion").asText()).isEqualTo("1.0");
    assertThat(json.path("tenantId").asText()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAV");
    assertThat(json.path("actorId").asText()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAW");
    assertThat(json.path("correlationId").asText()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAX");
    assertThat(json.path("aggregateType").asText()).isEqualTo("Tenant");
    assertThat(json.path("aggregateId").asText()).isEqualTo("01ARZ3NDEKTSV4RRFFQ69G5FAV");
    assertThat(json.path("occurredAt").asText()).isNotBlank();
    assertThat(json.path("after").path("status").asText()).isEqualTo("ACTIVE");
  }
}
