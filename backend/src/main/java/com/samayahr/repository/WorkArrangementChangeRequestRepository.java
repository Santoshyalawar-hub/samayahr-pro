package com.samayahr.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.samayahr.entity.WorkArrangementChangeRequest;

public interface WorkArrangementChangeRequestRepository extends JpaRepository<WorkArrangementChangeRequest, Long> {
    List<WorkArrangementChangeRequest> findByEmployeeIdAndTenantCodeAndCompanyIdOrderByRequestedAtDesc(
            Long employeeId, String tenantCode, Long companyId);
    List<WorkArrangementChangeRequest> findByTenantCodeAndCompanyIdAndStatusOrderByRequestedAtAsc(
            String tenantCode, Long companyId, String status);
    Optional<WorkArrangementChangeRequest> findByIdAndTenantCodeAndCompanyId(
            Long id, String tenantCode, Long companyId);
}
