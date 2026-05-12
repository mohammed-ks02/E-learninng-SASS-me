package com.school.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

class AuditClientTest {

  private HttpServer server;

  @AfterEach
  void tearDown() {
    if (server != null) {
      server.stop(0);
      server = null;
    }
  }

  @Test
  void constructorRejectsMissingInternalServiceAuthWhenAuditIsEnabled() {
    AuditClientProperties properties = new AuditClientProperties();
    properties.setBaseUrl("http://localhost");
    properties.setConnectTimeout(Duration.ofMillis(200));
    properties.setReadTimeout(Duration.ofMillis(200));

    InternalServiceAuthProperties authProperties = new InternalServiceAuthProperties();
    authProperties.setEnabled(true);

    assertThatThrownBy(() -> new AuditClient(
        RestClient.builder().build(),
        properties,
        "tenant-service",
        new KeycloakInternalServiceTokenProvider(
            RestClient.builder().build(),
            authProperties,
            "http://localhost/realms/school-saas"
        )
    ))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("school.internal.service-auth.client-id, client-secret and issuer-uri/token-uri");
  }

  @Test
  void readTimeoutReturnsPromptlyWhenAuditEndpointStalls() throws Exception {
    server = HttpServer.create(new InetSocketAddress(0), 0);
    server.setExecutor(Executors.newCachedThreadPool());
    server.createContext("/token", exchange -> {
      byte[] response = """
          {
            "access_token": "service-token",
            "expires_in": 300
          }
          """.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, response.length);
      try (OutputStream body = exchange.getResponseBody()) {
        body.write(response);
      }
    });
    server.createContext("/internal/audit-logs", exchange -> {
      try {
        Thread.sleep(2_000);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
      }
      byte[] response = "{}".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, response.length);
      try (OutputStream body = exchange.getResponseBody()) {
        body.write(response);
      } catch (IOException ignored) {
        // Client timed out and disconnected.
      }
    });
    server.start();

    Duration timeout = Duration.ofMillis(150);
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(timeout);
    requestFactory.setReadTimeout(timeout);

    AuditClient client = new AuditClient(
        RestClient.builder()
            .requestFactory(requestFactory)
            .baseUrl(baseUrl())
            .build(),
        properties(timeout, timeout),
        "tenant-service",
        tokenProvider()
    );

    long startedAt = System.nanoTime();
    client.record(sampleEntry());
    long elapsedMillis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();

    assertThat(elapsedMillis).isLessThan(1_500L);
  }

  @Test
  void recordUsesServiceBearerToken() throws Exception {
    AtomicReference<String> authorizationHeader = new AtomicReference<>();
    AtomicReference<String> correlationHeader = new AtomicReference<>();

    server = HttpServer.create(new InetSocketAddress(0), 0);
    server.setExecutor(Executors.newCachedThreadPool());
    server.createContext("/token", exchange -> {
      byte[] response = """
          {
            "access_token": "service-token",
            "expires_in": 300
          }
          """.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, response.length);
      try (OutputStream body = exchange.getResponseBody()) {
        body.write(response);
      }
    });
    server.createContext("/internal/audit-logs", exchange -> {
      authorizationHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
      correlationHeader.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
      byte[] response = "{}".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, response.length);
      try (OutputStream body = exchange.getResponseBody()) {
        body.write(response);
      }
    });
    server.start();

    AuditClient client = new AuditClient(
        RestClient.builder().baseUrl(baseUrl()).build(),
        properties(Duration.ofMillis(200), Duration.ofMillis(200)),
        "tenant-service",
        tokenProvider()
    );

    MDC.put(RequestContext.MDC_CORRELATION_ID, "corr-123");
    try {
      client.record(sampleEntry());
    } finally {
      MDC.remove(RequestContext.MDC_CORRELATION_ID);
    }

    assertThat(authorizationHeader.get()).isEqualTo("Bearer service-token");
    assertThat(correlationHeader.get()).isEqualTo("corr-123");
  }

  private AuditClientProperties properties(Duration connectTimeout, Duration readTimeout) {
    AuditClientProperties properties = new AuditClientProperties();
    properties.setBaseUrl(baseUrl());
    properties.setConnectTimeout(connectTimeout);
    properties.setReadTimeout(readTimeout);
    return properties;
  }

  private String baseUrl() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  private InternalServiceTokenProvider tokenProvider() {
    InternalServiceAuthProperties properties = new InternalServiceAuthProperties();
    properties.setEnabled(true);
    properties.setClientId("audit-service");
    properties.setClientSecret("audit-secret");
    properties.setTokenUri(baseUrl() + "/token");
    return new KeycloakInternalServiceTokenProvider(
        RestClient.builder().build(),
        properties,
        null
    );
  }

  private AuditEntry sampleEntry() {
    return new AuditEntry(
        "01ARZ3NDEKTSV4RRFFQ69G5FAV",
        "actor-1",
        "SCHOOL_ADMIN",
        "INVOICE_PAID",
        "Invoice",
        "01ARZ3NDEKTSV4RRFFQ69G5FB1",
        null,
        null,
        "01ARZ3NDEKTSV4RRFFQ69G5FC1",
        "finance-service"
    );
  }
}
