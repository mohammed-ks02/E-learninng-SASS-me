package com.school.finance.api;

import com.school.finance.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/invoices")
@Tag(name = "Invoices", description = "Invoice management")
public class InvoiceController {
  private final InvoiceService invoiceService;

  public InvoiceController(InvoiceService invoiceService) {
    this.invoiceService = invoiceService;
  }

  @PostMapping("/generate")
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','ACCOUNTING')")
  @Operation(summary = "Generate invoice")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Invoice generated"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<InvoiceResponse> generateInvoice(@Valid @RequestBody GenerateInvoiceRequest request) {
    InvoiceService.InvoiceGenerationResult result = invoiceService.generateInvoice(request);
    if (!result.created()) {
      return ResponseEntity.ok(result.response());
    }

    URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/invoices/{id}")
        .buildAndExpand(result.response().id())
        .toUri();
    return ResponseEntity.created(location).body(result.response());
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ACCOUNTING','PARENT')")
  @Operation(summary = "List invoices")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Invoices returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<InvoiceResponse> listInvoices(
      @RequestParam(required = false) String studentId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return invoiceService.listInvoices(studentId, page, size);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('ACCOUNTING','PARENT')")
  @Operation(summary = "Get invoice")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Invoice returned"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Invoice not found")
  })
  public InvoiceResponse getInvoice(@PathVariable String id) {
    return invoiceService.getInvoice(id);
  }
}
