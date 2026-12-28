package com.samayahr.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.samayahr.entity.CompanyShift;

public interface CompanyShiftRepository extends JpaRepository<CompanyShift, Long> {
    List<CompanyShift> findByTenantCodeAndCompanyIdOrderByShiftNameAsc(String tenantCode, Long companyId);
    Optional<CompanyShift> findByIdAndTenantCodeAndCompanyId(Long id, String tenantCode, Long companyId);
    boolean existsByTenantCodeAndShiftCodeIgnoreCase(String tenantCode, String shiftCode);
    boolean existsByTenantCodeAndShiftCodeIgnoreCaseAndIdNot(String tenantCode, String shiftCode, Long id);
}
