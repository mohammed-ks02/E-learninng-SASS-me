package com.school.comm.config;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "school.storage")
public class StorageProperties {
  public static final long DEFAULT_MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;

  private URI endpoint = URI.create("http://localhost:9000");
  private String region = "us-east-1";
  private String accessKey;
  private String secretKey;
  private String bucket = "school-media";
  private long presignDurationMinutes = 15;
  private Set<String> allowedContentTypes = new LinkedHashSet<>(
      List.of("application/pdf", "image/jpeg", "image/png", "image/webp")
  );
  private long maxFileSizeBytes = DEFAULT_MAX_FILE_SIZE_BYTES;

  public URI getEndpoint() {
    return endpoint;
  }

  public void setEndpoint(URI endpoint) {
    this.endpoint = endpoint;
  }

  public String getRegion() {
    return region;
  }

  public void setRegion(String region) {
    this.region = region;
  }

  public String getAccessKey() {
    return accessKey;
  }

  public void setAccessKey(String accessKey) {
    this.accessKey = accessKey;
  }

  public String getSecretKey() {
    return secretKey;
  }

  public void setSecretKey(String secretKey) {
    this.secretKey = secretKey;
  }

  public String getBucket() {
    return bucket;
  }

  public void setBucket(String bucket) {
    this.bucket = bucket;
  }

  public long getPresignDurationMinutes() {
    return presignDurationMinutes;
  }

  public void setPresignDurationMinutes(long presignDurationMinutes) {
    this.presignDurationMinutes = presignDurationMinutes;
  }

  public Set<String> getAllowedContentTypes() {
    return allowedContentTypes;
  }

  public void setAllowedContentTypes(Set<String> allowedContentTypes) {
    this.allowedContentTypes = allowedContentTypes == null
        ? new LinkedHashSet<>()
        : new LinkedHashSet<>(allowedContentTypes);
  }

  public long getMaxFileSizeBytes() {
    return maxFileSizeBytes;
  }

  public void setMaxFileSizeBytes(long maxFileSizeBytes) {
    this.maxFileSizeBytes = maxFileSizeBytes;
  }
}
