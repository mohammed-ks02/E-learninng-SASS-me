package com.school.sis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.school.core.constants.HeaderNames;
import com.school.web.InternalServiceTokenProvider;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

class CommNotificationClientTest {

  private HttpServer server;

  @AfterEach
  void tearDown() {
    if (server != null) {
      server.stop(0);
      server = null;
    }
  }

  @Test
  void sendAttendanceAlertUsesServiceTokenAndTenantHeaders() throws Exception {
    AtomicReference<String> authorizationHeader = new AtomicReference<>();
    AtomicReference<String> tenantHeader = new AtomicReference<>();
    AtomicReference<String> correlationHeader = new AtomicReference<>();

    server = HttpServer.create(new InetSocketAddress(0), 0);
    server.setExecutor(Executors.newCachedThreadPool());
    server.createContext("/internal/notifications", exchange -> {
      authorizationHeader.set(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
      tenantHeader.set(exchange.getRequestHeaders().getFirst(HeaderNames.TENANT_ID));
      correlationHeader.set(exchange.getRequestHeaders().getFirst(HeaderNames.CORRELATION_ID));
      exchange.sendResponseHeaders(200, -1);
      exchange.close();
    });
    server.start();

    InternalServiceTokenProvider tokenProvider = mock(InternalServiceTokenProvider.class);
    when(tokenProvider.accessToken()).thenReturn("service-jwt-token");

    CommNotificationClient client = new CommNotificationClient(
        RestClient.builder(),
        tokenProvider,
        baseUrl(),
        true
    );

    client.sendAttendanceAlert(
        "tenant-alpha",
        "parent-1",
        "student-1",
        7L,
        5,
        "corr-123"
    );

    assertThat(authorizationHeader.get()).isEqualTo("Bearer service-jwt-token");
    assertThat(tenantHeader.get()).isEqualTo("tenant-alpha");
    assertThat(correlationHeader.get()).isEqualTo("corr-123");
  }

  @Test
  void sendAttendanceAlertDoesNothingWhenClientDisabled() throws Exception {
    AtomicBoolean called = new AtomicBoolean(false);

    server = HttpServer.create(new InetSocketAddress(0), 0);
    server.setExecutor(Executors.newCachedThreadPool());
    server.createContext("/internal/notifications", exchange -> {
      called.set(true);
      exchange.sendResponseHeaders(200, -1);
      exchange.close();
    });
    server.start();

    CommNotificationClient client = new CommNotificationClient(
        RestClient.builder(),
        mock(InternalServiceTokenProvider.class),
        baseUrl(),
        false
    );

    client.sendAttendanceAlert(
        "tenant-alpha",
        "parent-1",
        "student-1",
        7L,
        5,
        "corr-123"
    );

    assertThat(called.get()).isFalse();
  }

  private String baseUrl() {
    return "http://localhost:" + server.getAddress().getPort();
  }
}
