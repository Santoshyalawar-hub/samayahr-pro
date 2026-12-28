package com.samayahr.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.samayahr.entity.CompanyHoliday;

public interface CompanyHolidayRepository extends JpaRepository<CompanyHoliday, Long> {
    List<CompanyHoliday> findByTenantCodeAndCompanyIdOrderByHolidayDateAsc(String tenantCode, Long companyId);
    List<CompanyHoliday> findByTenantCodeAndCompanyIdAndActiveTrue(String tenantCode, Long companyId);
    Optional<CompanyHoliday> findByIdAndTenantCodeAndCompanyId(Long id, String tenantCode, Long companyId);
}
