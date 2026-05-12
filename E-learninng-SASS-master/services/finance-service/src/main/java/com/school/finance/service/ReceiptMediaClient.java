package com.school.finance.service;

import com.school.core.constants.HeaderNames;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.web.InternalServiceTokenProvider;
import com.school.web.RequestContext;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ReceiptMediaClient {
  private final RestClient restClient;
  private final boolean enabled;
  private final InternalServiceTokenProvider tokenProvider;

  public ReceiptMediaClient(
      RestClient.Builder restClientBuilder,
      InternalServiceTokenProvider tokenProvider,
      @Value("${school.comm.client.base-url:http://localhost:8086}") String baseUrl,
      @Value("${school.comm.client.enabled:true}") boolean enabled
  ) {
    this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    this.tokenProvider = tokenProvider;
    this.enabled = enabled;
  }

  public UploadResult uploadReceiptPdf(
      String tenantId,
      String uploadedBy,
      String filename,
      byte[] bytes,
      String correlationId,
      String ignoredBearerToken
  ) {
    if (!enabled) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Comm client is disabled");
    }
    if (bytes == null || bytes.length == 0) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "Receipt PDF must not be empty");
    }

    InternalUploadResponse response = restClient.post()
        .uri("/internal/media/upload-bytes")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.accessToken())
        .header(HeaderNames.TENANT_ID, tenantId)
        .header(HeaderNames.CORRELATION_ID, correlationId == null ? "" : correlationId)
        .contentType(MediaType.APPLICATION_JSON)
        .body(new InternalUploadRequest(
            filename,
            "application/pdf",
            Base64.getEncoder().encodeToString(bytes),
            tenantId,
            uploadedBy
        ))
        .retrieve()
        .body(InternalUploadResponse.class);

    if (response == null || RequestContext.normalize(response.mediaId()) == null) {
      throw new DomainException(ErrorCode.SERVICE_UNAVAILABLE, "Comm service did not return a mediaId");
    }
    return new UploadResult(response.mediaId(), response.presignedDownloadUrl());
  }

  public record UploadResult(String mediaId, String presignedDownloadUrl) {
  }

  private record InternalUploadRequest(
      String filename,
      String contentType,
      String bytes,
      String tenantId,
      String uploadedBy
  ) {
  }

  private record InternalUploadResponse(String mediaId, String presignedDownloadUrl) {
  }
}
