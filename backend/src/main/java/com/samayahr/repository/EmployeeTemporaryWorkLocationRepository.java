package com.samayahr.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.samayahr.entity.EmployeeTemporaryWorkLocation;

public interface EmployeeTemporaryWorkLocationRepository extends JpaRepository<EmployeeTemporaryWorkLocation, Long> {
    List<EmployeeTemporaryWorkLocation> findByTenantCodeAndCompanyIdAndEmployeeIdOrderByEffectiveFromDesc(
            String tenantCode, Long companyId, Long employeeId);

    Optional<EmployeeTemporaryWorkLocation> findFirstByTenantCodeAndCompanyIdAndEmployeeIdAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
            String tenantCode, Long companyId, Long employeeId, LocalDate dateFrom, LocalDate dateTo);

    Optional<EmployeeTemporaryWorkLocation> findByIdAndTenantCodeAndCompanyIdAndEmployeeId(
            Long id, String tenantCode, Long companyId, Long employeeId);

    @Query("select count(t) > 0 from EmployeeTemporaryWorkLocation t where t.tenantCode = :tenantCode "
            + "and t.companyId = :companyId and t.employeeId = :employeeId "
            + "and (:excludeId is null or t.id <> :excludeId) "
            + "and t.effectiveFrom <= :toDate and t.effectiveTo >= :fromDate")
    boolean existsOverlap(@Param("tenantCode") String tenantCode, @Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId, @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate, @Param("excludeId") Long excludeId);
}
