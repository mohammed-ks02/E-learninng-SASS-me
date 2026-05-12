package com.school.finance.api;

import com.school.finance.service.ReportService;
import java.nio.charset.StandardCharsets;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reports")
@PreAuthorize("hasAnyRole('ACCOUNTING','DIRECTION')")
@Tag(name = "Finance Reports", description = "Finance reporting")
public class ReportController {
  private final ReportService reportService;

  public ReportController(ReportService reportService) {
    this.reportService = reportService;
  }

  @GetMapping("/unpaid")
  @Operation(summary = "List unpaid invoices")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Unpaid invoices returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<InvoiceResponse> listUnpaidInvoices(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return reportService.listUnpaidInvoices(page, size);
  }

  @GetMapping("/collections")
  @Operation(summary = "Get collections report")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Collections report returned"),
      @ApiResponse(responseCode = "400", description = "Invalid report parameters"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public CollectionsReportResponse collections(
      @RequestParam Instant from,
      @RequestParam Instant to,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return reportService.collections(from, to, page, size);
  }

  @GetMapping("/unpaid/export")
  @Operation(summary = "Export unpaid invoices to CSV")
  public ResponseEntity<byte[]> exportUnpaidInvoices() {
    return csvResponse("unpaid-invoices.csv", reportService.exportUnpaidInvoicesCsv());
  }

  @GetMapping("/collections/export")
  @Operation(summary = "Export collections to CSV")
  public ResponseEntity<byte[]> exportCollections(
      @RequestParam Instant from,
      @RequestParam Instant to
  ) {
    return csvResponse("collections.csv", reportService.exportCollectionsCsv(from, to));
  }

  private ResponseEntity<byte[]> csvResponse(String filename, String content) {
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType("text/csv"))
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .body(content.getBytes(StandardCharsets.UTF_8));
  }
}
