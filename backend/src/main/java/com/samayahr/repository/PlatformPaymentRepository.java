package com.samayahr.repository;

import com.samayahr.entity.PlatformPayment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformPaymentRepository extends JpaRepository<PlatformPayment, Long> {
    List<PlatformPayment> findAllByInvoiceIdOrderByPaymentDateDescIdDesc(Long invoiceId);
    List<PlatformPayment> findAllByCompanyIdOrderByPaymentDateDescIdDesc(Long companyId);
    List<PlatformPayment> findAllByOrderByPaymentDateDescIdDesc();
    @Query("select coalesce(sum(p.amount), 0) from PlatformPayment p where p.invoiceId = :invoiceId")
    java.math.BigDecimal sumByInvoiceId(@Param("invoiceId") Long invoiceId);
}
