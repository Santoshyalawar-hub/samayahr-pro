package com.samayahr.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.samayahr.entity.TenantWorkPolicy;

public interface TenantWorkPolicyRepository extends JpaRepository<TenantWorkPolicy, Long> {
    Optional<TenantWorkPolicy> findByTenantCodeAndCompanyId(String tenantCode, Long companyId);
}
