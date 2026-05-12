package com.school.learning.api;

import java.time.Instant;

public record ReportCardPdfResponse(
    String reportCardId,
    String mediaId,
    String url,
    Instant expiresAt
) {
}
