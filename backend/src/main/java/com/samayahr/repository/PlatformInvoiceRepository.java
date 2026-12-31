package com.samayahr.repository;

import com.samayahr.entity.PlatformInvoice;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformInvoiceRepository extends JpaRepository<PlatformInvoice, Long> {
    List<PlatformInvoice> findAllByCompanyIdOrderByInvoiceDateDescIdDesc(Long companyId);
    List<PlatformInvoice> findAllByOrderByInvoiceDateDescIdDesc();
    Optional<PlatformInvoice> findByIdAndCompanyId(Long id, Long companyId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from PlatformInvoice i where i.id = :id")
    Optional<PlatformInvoice> findLockedById(@Param("id") Long id);
    long countByInvoiceNumberStartingWith(String prefix);
}
