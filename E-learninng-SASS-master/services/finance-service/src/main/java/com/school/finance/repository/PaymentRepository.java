package com.school.finance.repository;

import com.school.finance.domain.Payment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, String> {
  Optional<Payment> findByTenantIdAndId(String tenantId, String id);

  Page<Payment> findAllByTenantIdAndInvoiceId(String tenantId, String invoiceId, Pageable pageable);

  Page<Payment> findAllByTenantIdAndPaidAtBetween(String tenantId, Instant from, Instant to, Pageable pageable);

  List<Payment> findAllByTenantIdAndPaidAtBetweenOrderByPaidAtDescCreatedAtDesc(String tenantId, Instant from, Instant to);

  @Query(
      "select coalesce(sum(p.amount), 0) from Payment p where p.tenantId = :tenantId and p.invoiceId = :invoiceId"
  )
  BigDecimal sumAmountByTenantIdAndInvoiceId(
      @Param("tenantId") String tenantId,
      @Param("invoiceId") String invoiceId
  );

  @Query(
      """
          select p.currency, coalesce(sum(p.amount), 0)
          from Payment p
          where p.tenantId = :tenantId
            and p.paidAt between :from and :to
          group by p.currency
          """
  )
  List<Object[]> sumAmountsByTenantIdAndPaidAtBetween(
      @Param("tenantId") String tenantId,
      @Param("from") Instant from,
      @Param("to") Instant to
  );

  @Query(
      """
          select p.id as paymentId,
                 p.invoiceId as invoiceId,
                 i.studentId as studentId,
                 p.amount as amount,
                 p.currency as currency,
                 p.method as method,
                 p.paidAt as paidAt,
                 p.reference as reference
          from Payment p
          join Invoice i on i.id = p.invoiceId
          where p.tenantId = :tenantId
            and p.paidAt between :from and :to
          order by p.paidAt desc, p.createdAt desc
          """
  )
  List<PaymentExportRow> findExportRowsByTenantIdAndPaidAtBetween(
      @Param("tenantId") String tenantId,
      @Param("from") Instant from,
      @Param("to") Instant to
  );

  interface PaymentExportRow {
    String getPaymentId();

    String getInvoiceId();

    String getStudentId();

    BigDecimal getAmount();

    String getCurrency();

    String getMethod();

    Instant getPaidAt();

    String getReference();
  }
}
