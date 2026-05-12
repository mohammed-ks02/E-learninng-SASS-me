package com.school.comm.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.web.InternalServiceTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class PeopleDirectoryClientTest {

  @Test
  void hasActorRoleWhenClientDisabledThrowsServiceUnavailable() {
    PeopleDirectoryClient client = new PeopleDirectoryClient(
        RestClient.builder(),
        mock(InternalServiceTokenProvider.class),
        "http://localhost:8083",
        false
    );

    assertThatThrownBy(() -> client.hasActorRole("tenant-1", "actor-1", "PARENT", "corr-1"))
        .isInstanceOf(DomainException.class)
        .satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((DomainException) ex).getCode())
            .isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
  }
}
