package com.samayahr.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.samayahr.entity.EmployeeWorkAssignment;

public interface EmployeeWorkAssignmentRepository extends JpaRepository<EmployeeWorkAssignment, Long> {
    @Query("select count(a) > 0 from EmployeeWorkAssignment a where a.employeeId = :employeeId "
            + "and a.tenantCode = :tenantCode and a.companyId = :companyId "
            + "and (:excludeId is null or a.id <> :excludeId) "
            + "and (:effectiveTo is null or a.effectiveFrom <= :effectiveTo) "
            + "and (a.effectiveTo is null or a.effectiveTo >= :effectiveFrom)")
    boolean existsOverlapping(@Param("employeeId") Long employeeId,
            @Param("tenantCode") String tenantCode, @Param("companyId") Long companyId,
            @Param("effectiveFrom") LocalDate effectiveFrom, @Param("effectiveTo") LocalDate effectiveTo,
            @Param("excludeId") Long excludeId);

    @Query("select a from EmployeeWorkAssignment a where a.employeeId = :employeeId "
            + "and a.tenantCode = :tenantCode and a.companyId = :companyId "
            + "and a.effectiveFrom <= :date and (a.effectiveTo is null or a.effectiveTo >= :date) "
            + "order by a.effectiveFrom desc")
    List<EmployeeWorkAssignment> findEffective(@Param("employeeId") Long employeeId,
            @Param("tenantCode") String tenantCode, @Param("companyId") Long companyId,
            @Param("date") LocalDate date);

    @Query("select a from EmployeeWorkAssignment a where a.tenantCode = :tenantCode "
            + "and a.companyId = :companyId and a.effectiveFrom <= :date "
            + "and (a.effectiveTo is null or a.effectiveTo >= :date) "
            + "order by a.effectiveFrom desc")
    List<EmployeeWorkAssignment> findEffectiveForCompany(@Param("tenantCode") String tenantCode,
            @Param("companyId") Long companyId, @Param("date") LocalDate date);

    @Query("select a from EmployeeWorkAssignment a where a.tenantCode = :tenantCode and a.companyId = :companyId "
            + "and a.employeeId in :employeeIds and a.effectiveFrom <= :date "
            + "and (a.effectiveTo is null or a.effectiveTo >= :date) order by a.effectiveFrom desc")
    List<EmployeeWorkAssignment> findEffectiveForEmployees(@Param("tenantCode") String tenantCode,
            @Param("companyId") Long companyId, @Param("employeeIds") List<Long> employeeIds,
            @Param("date") LocalDate date);

    List<EmployeeWorkAssignment> findByEmployeeIdAndTenantCodeAndCompanyIdOrderByEffectiveFromDesc(
            Long employeeId, String tenantCode, Long companyId);

    Optional<EmployeeWorkAssignment> findByIdAndTenantCodeAndCompanyId(Long id, String tenantCode, Long companyId);

    Optional<EmployeeWorkAssignment> findFirstByEmployeeIdAndTenantCodeAndCompanyIdAndEffectiveToIsNullOrderByEffectiveFromDesc(
            Long employeeId, String tenantCode, Long companyId);

    boolean existsByPrimaryOfficeIdAndTenantCodeAndCompanyId(Long primaryOfficeId, String tenantCode, Long companyId);
}
