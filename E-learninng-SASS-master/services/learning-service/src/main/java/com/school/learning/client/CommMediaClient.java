package com.school.learning.client;

import com.school.core.constants.HeaderNames;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.learning.service.CurrentActorService;
import com.school.web.InternalServiceTokenProvider;
import com.school.web.RequestContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CommMediaClient {
  private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

  private final RestClient restClient;
  private final CurrentActorService currentActorService;
  private final InternalServiceTokenProvider tokenProvider;
  private final boolean enabled;

  public CommMediaClient(
      RestClient.Builder restClientBuilder,
      CurrentActorService currentActorService,
      InternalServiceTokenProvider tokenProvider,
      @Value("${school.comm.client.base-url:http://localhost:8086}") String baseUrl,
      @Value("${school.comm.client.enabled:true}") boolean enabled
  ) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.currentActorService = currentActorService;
    this.tokenProvider = tokenProvider;
    this.enabled = enabled;
  }

  public String uploadReportCardPdf(String tenantId, String filename, byte[] bytes, String correlationId) {
    if (!enabled) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Comm media client is disabled");
    }
    if (bytes == null || bytes.length == 0) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "Report card PDF must not be empty");
    }

    String bearerToken = currentActorService.bearerToken();
    PresignedUrlResponse presigned = restClient.post()
        .uri("/media/presign-upload")
        .headers(headers -> applyHeaders(headers, tenantId, correlationId, bearerToken))
        .body(new PresignUploadRequest(filename, "application/pdf", (long) bytes.length))
        .retrieve()
        .body(PresignedUrlResponse.class);

    if (presigned == null || RequestContext.normalize(presigned.mediaId()) == null
        || RequestContext.normalize(presigned.url()) == null) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Comm service did not return a valid upload URL");
    }

    uploadBytes(presigned.url(), bytes);

    restClient.patch()
        .uri("/media/{id}/confirm", presigned.mediaId())
        .headers(headers -> applyHeaders(headers, tenantId, correlationId, bearerToken))
        .retrieve()
        .toBodilessEntity();

    return presigned.mediaId();
  }

  public DownloadUrl resolveDownloadUrl(String tenantId, String mediaId, String correlationId) {
    if (!enabled) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Comm media client is disabled");
    }

    PresignedUrlResponse presigned = restClient.get()
        .uri("/internal/media/{id}/presign-download", mediaId)
        .headers(headers -> applyHeaders(headers, tenantId, correlationId, tokenProvider.accessToken()))
        .accept(MediaType.APPLICATION_JSON)
        .retrieve()
        .body(PresignedUrlResponse.class);

    if (presigned == null || RequestContext.normalize(presigned.url()) == null) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Comm service did not return a valid download URL");
    }
    return new DownloadUrl(presigned.mediaId(), presigned.url(), presigned.expiresAt());
  }

  private void uploadBytes(String url, byte[] bytes) {
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
          .header("Content-Type", "application/pdf")
          .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
          .build();
      HttpResponse<Void> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
      if (response.statusCode() >= 400) {
        throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Failed to upload report card PDF");
      }
    } catch (DomainException ex) {
      throw ex;
    } catch (Exception ex) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Failed to upload report card PDF", ex);
    }
  }

  private void applyHeaders(HttpHeaders headers, String tenantId, String correlationId, String bearerToken) {
    headers.setBearerAuth(bearerToken);
    headers.set(HeaderNames.TENANT_ID, tenantId);
    String normalizedCorrelationId = RequestContext.normalize(correlationId);
    if (normalizedCorrelationId != null) {
      headers.set(HeaderNames.CORRELATION_ID, normalizedCorrelationId);
    }
  }

  public record DownloadUrl(String mediaId, String url, Instant expiresAt) {
  }

  private record PresignUploadRequest(String filename, String contentType, Long sizeBytes) {
  }

  private record PresignedUrlResponse(
      String mediaId,
      String bucket,
      String objectKey,
      String url,
      Instant expiresAt
  ) {
  }
}
