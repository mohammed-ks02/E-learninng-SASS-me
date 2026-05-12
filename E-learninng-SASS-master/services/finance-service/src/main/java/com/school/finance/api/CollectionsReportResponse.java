package com.school.finance.api;

import com.school.finance.domain.Payment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;

public record CollectionsReportResponse(
    List<PaymentResponse> content,
    int page,
    int size,
    long totalElements,
    int totalPages,
    Instant from,
    Instant to,
    Map<String, BigDecimal> totalsByCurrency
) {
  public static CollectionsReportResponse from(
      Page<Payment> page,
      Instant from,
      Instant to,
      Map<String, BigDecimal> totalsByCurrency
  ) {
    return new CollectionsReportResponse(
        page.getContent().stream().map(PaymentResponse::from).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages(),
        from,
        to,
        totalsByCurrency
    );
  }
}
