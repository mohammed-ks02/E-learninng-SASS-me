package com.school.finance.repository;

import com.school.finance.domain.Invoice;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, String> {
  Optional<Invoice> findByTenantIdAndId(String tenantId, String id);

  Optional<Invoice> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

  Page<Invoice> findAllByTenantId(String tenantId, Pageable pageable);

  Page<Invoice> findAllByTenantIdAndStudentId(String tenantId, String studentId, Pageable pageable);

  Page<Invoice> findAllByTenantIdAndParentId(String tenantId, String parentId, Pageable pageable);

  Page<Invoice> findAllByTenantIdAndParentIdAndStudentId(
      String tenantId,
      String parentId,
      String studentId,
      Pageable pageable
  );

  Page<Invoice> findAllByTenantIdAndStatusIn(String tenantId, Collection<String> statuses, Pageable pageable);

  List<Invoice> findAllByTenantIdAndStatusInAndDueDateBefore(
      String tenantId,
      Collection<String> statuses,
      LocalDate dueDate
  );

  List<Invoice> findAllByTenantIdAndStatusInOrderByDueDateAscCreatedAtDesc(String tenantId, Collection<String> statuses);

  @Query("select distinct i.tenantId from Invoice i where i.status = 'ISSUED' and i.dueDate < :today and i.tenantId is not null")
  List<String> findTenantIdsWithOverdueInvoices(@Param("today") LocalDate today);
}
