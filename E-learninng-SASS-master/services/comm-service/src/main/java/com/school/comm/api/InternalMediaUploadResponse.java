package com.school.comm.api;

import java.time.Instant;

public record InternalMediaUploadResponse(
    String mediaId,
    String presignedDownloadUrl,
    Instant expiresAt
) {
}
