package com.samayahr.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.samayahr.entity.OfficeLocation;

public interface OfficeLocationRepository extends JpaRepository<OfficeLocation, Long> {
    List<OfficeLocation> findByTenantCodeAndCompanyIdOrderByOfficeNameAsc(String tenantCode, Long companyId);
    Optional<OfficeLocation> findByIdAndTenantCodeAndCompanyId(Long id, String tenantCode, Long companyId);
}
