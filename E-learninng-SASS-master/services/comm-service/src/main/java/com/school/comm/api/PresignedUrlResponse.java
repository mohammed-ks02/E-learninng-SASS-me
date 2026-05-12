package com.school.comm.api;

import java.time.Instant;

public record PresignedUrlResponse(
    String mediaId,
    String bucket,
    String objectKey,
    String url,
    Instant expiresAt
) {
}
