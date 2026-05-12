package com.school.finance.api;

import com.school.core.paging.PageResult;
import com.school.finance.service.CurrentActorService;
import com.school.finance.service.PaymentService;
import com.school.finance.service.ReceiptService;
import com.school.finance.service.RequestAuditContext;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/invoices/{invoiceId}/payments")
@PreAuthorize("hasRole('ACCOUNTING')")
@Tag(name = "Payments", description = "Invoice payment management")
public class PaymentController {
  private final PaymentService paymentService;
  private final ReceiptService receiptService;
  private final RequestAuditContext requestAuditContext;
  private final CurrentActorService currentActorService;

  public PaymentController(
      PaymentService paymentService,
      ReceiptService receiptService,
      RequestAuditContext requestAuditContext,
      CurrentActorService currentActorService
  ) {
    this.paymentService = paymentService;
    this.receiptService = receiptService;
    this.requestAuditContext = requestAuditContext;
    this.currentActorService = currentActorService;
  }

  @PostMapping
  @Operation(summary = "Record payment")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Payment recorded"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<PaymentResponse> recordPayment(
      @PathVariable String invoiceId,
      @Valid @RequestBody RecordPaymentRequest request
  ) {
    PaymentResponse response = paymentService.recordPayment(invoiceId, request);
    receiptService.generateReceiptAsync(
        response.id(),
        response.tenantId(),
        requestAuditContext.correlationId(),
        requestAuditContext.actorId(),
        requestAuditContext.actorRole(),
        currentActorService.bearerToken()
    );
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @Operation(summary = "List invoice payments")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Payments returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResult<PaymentResponse> listPayments(
      @PathVariable String invoiceId,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
  ) {
    return paymentService.listPayments(invoiceId, page, size);
  }
}
