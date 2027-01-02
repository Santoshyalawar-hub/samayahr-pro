package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.entity.User;
import com.samayahr.entity.Company;
import com.samayahr.entity.TenantWorkPolicy;
import com.samayahr.entity.OfficeLocation;
import com.samayahr.repository.CompanyShiftRepository;
import com.samayahr.repository.EmployeeWorkAssignmentRepository;
import com.samayahr.repository.OfficeLocationRepository;
import com.samayahr.repository.TenantWorkPolicyRepository;
import com.samayahr.repository.UserRepository;

class WorkArrangementServiceTest {
    @Test
    void employeeArrangementListUsesCompanyScopedServerSearchAndBulkReadyPages() {
        UserService users = mock(UserService.class);
        User actor = new User();
        actor.setId(4L);
        actor.setRole(User.Role.SUPER_ADMIN);
        actor.setTenantCode("NORTH");
        actor.setCompanyId(10L);
        when(users.getCurrentUser()).thenReturn(actor);

        User employee = new User();
        employee.setId(25L);
        employee.setFullName("Asha Employee");
        employee.setEmployeeId("N-025");
        employee.setDepartment("Engineering");
        UserRepository employeeRepository = mock(UserRepository.class);
        when(employeeRepository.countWorkArrangementEmployees("NORTH", 10L, "asha", "ALL", LocalDate.now())).thenReturn(6L);
        when(employeeRepository.findWorkArrangementEmployees(org.mockito.ArgumentMatchers.eq("NORTH"),
                org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.eq("asha"),
                org.mockito.ArgumentMatchers.eq("ALL"), org.mockito.ArgumentMatchers.eq(LocalDate.now()),
                org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of(employee)));

        EmployeeWorkAssignmentRepository assignments = mock(EmployeeWorkAssignmentRepository.class);
        when(assignments.findEffectiveForEmployees("NORTH", 10L, java.util.List.of(25L), LocalDate.now()))
                .thenReturn(java.util.List.of());
        WorkArrangementService service = new WorkArrangementService(users, employeeRepository,
                mock(TenantWorkPolicyRepository.class), mock(OfficeLocationRepository.class),
                mock(CompanyShiftRepository.class), assignments,
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class),
                mock(com.samayahr.repository.CompanyHolidayRepository.class),
                mock(com.samayahr.repository.CompanyRepository.class));

        var result = service.employeeAssignmentPage("asha", "ALL", 1);

        assertEquals(1, result.page());
        assertEquals(500, result.pageSize());
        assertEquals(6, result.total());
        assertEquals("Asha Employee", result.employees().get(0).name());
        assertNull(result.employees().get(0).workMode());
        verify(employeeRepository).findWorkArrangementEmployees(org.mockito.ArgumentMatchers.eq("NORTH"),
                org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.eq("asha"),
                org.mockito.ArgumentMatchers.eq("ALL"), org.mockito.ArgumentMatchers.eq(LocalDate.now()),
                org.mockito.ArgumentMatchers.any(Pageable.class));
    }

    @Test
    void assignedOfficeCannotBeRemoved() {
        UserService users = mock(UserService.class);
        User actor = new User();
        actor.setId(4L);
        actor.setRole(User.Role.SUPER_ADMIN);
        actor.setTenantCode("NORTH");
        actor.setCompanyId(10L);
        when(users.getCurrentUser()).thenReturn(actor);
        OfficeLocation office = new OfficeLocation();
        office.setId(20L);
        OfficeLocationRepository offices = mock(OfficeLocationRepository.class);
        when(offices.findByIdAndTenantCodeAndCompanyId(20L, "NORTH", 10L)).thenReturn(Optional.of(office));
        EmployeeWorkAssignmentRepository assignments = mock(EmployeeWorkAssignmentRepository.class);
        when(assignments.existsByPrimaryOfficeIdAndTenantCodeAndCompanyId(20L, "NORTH", 10L)).thenReturn(true);
        WorkArrangementService service = new WorkArrangementService(users, mock(UserRepository.class),
                mock(TenantWorkPolicyRepository.class), offices, mock(CompanyShiftRepository.class), assignments,
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class),
                mock(com.samayahr.repository.CompanyHolidayRepository.class),
                mock(com.samayahr.repository.CompanyRepository.class));

        assertThrows(IllegalStateException.class, () -> service.deleteOffice(20L));
    }

    @Test
    void weeklyShiftRotationRepeatsFromItsAnchorDate() {
        LocalDate anchor = LocalDate.of(2026, 12, 28);
        assertEquals(0, WorkArrangementService.weeklyRotationIndex(anchor, anchor, 3));
        assertEquals(1, WorkArrangementService.weeklyRotationIndex(anchor, anchor.plusDays(7), 3));
        assertEquals(2, WorkArrangementService.weeklyRotationIndex(anchor, anchor.plusDays(14), 3));
        assertEquals(0, WorkArrangementService.weeklyRotationIndex(anchor, anchor.plusDays(21), 3));
        assertEquals(2, WorkArrangementService.weeklyRotationIndex(anchor, anchor.minusDays(7), 3));
    }

    @Test
    void globalAdminWorkModeSwitchesUpdateOnlyTheSelectedCompanyPolicy() {
        UserService users = mock(UserService.class);
        User actor = new User();
        actor.setRole(User.Role.GLOBAL_ADMIN);
        when(users.getCurrentUser()).thenReturn(actor);
        com.samayahr.repository.CompanyRepository companies = mock(com.samayahr.repository.CompanyRepository.class);
        Company company = new Company();
        company.setId(10L);
        company.setTenantCode("NORTH");
        when(companies.findById(10L)).thenReturn(Optional.of(company));
        TenantWorkPolicy policy = new TenantWorkPolicy();
        policy.setTenantCode("NORTH");
        policy.setCompanyId(10L);
        policy.setWfoEnabled(true);
        policy.setGeofenceEnabled(true);
        policy.setWfhEnabled(false);
        policy.setHybridEnabled(false);
        TenantWorkPolicyRepository policies = mock(TenantWorkPolicyRepository.class);
        when(policies.findByTenantCodeAndCompanyId("NORTH", 10L)).thenReturn(Optional.of(policy));

        WorkArrangementService service = new WorkArrangementService(users, mock(UserRepository.class), policies,
                mock(OfficeLocationRepository.class), mock(CompanyShiftRepository.class),
                mock(EmployeeWorkAssignmentRepository.class),
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class),
                mock(com.samayahr.repository.CompanyHolidayRepository.class), companies);

        service.saveWorkModesForGlobalAdmin(10L, new WorkArrangementRequests.CompanyWorkModes(true, true));

        assertEquals(true, policy.isWfhEnabled());
        assertEquals(true, policy.isHybridEnabled());
        assertEquals(true, policy.isWfoEnabled());
        assertEquals(true, policy.isGeofenceEnabled());
        verify(policies).save(policy);
    }

    @Test
    void tenantAdminCannotAssignAnotherTenantEmployee() {
        UserService users = mock(UserService.class);
        UserRepository userRepository = mock(UserRepository.class);
        User actor = new User();
        actor.setId(1L);
        actor.setRole(User.Role.SUPER_ADMIN);
        actor.setTenantCode("NORTH");
        actor.setCompanyId(10L);
        User foreignEmployee = new User();
        foreignEmployee.setId(90L);
        foreignEmployee.setRole(User.Role.EMPLOYEE);
        foreignEmployee.setTenantCode("SOUTH");
        foreignEmployee.setCompanyId(20L);
        when(users.getCurrentUser()).thenReturn(actor);
        when(userRepository.findByIdAndDeletedAtIsNull(90L)).thenReturn(Optional.of(foreignEmployee));

        WorkArrangementService service = new WorkArrangementService(users, userRepository,
                mock(TenantWorkPolicyRepository.class), mock(OfficeLocationRepository.class),
                mock(CompanyShiftRepository.class), mock(EmployeeWorkAssignmentRepository.class),
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class), mock(com.samayahr.repository.CompanyHolidayRepository.class),
                mock(com.samayahr.repository.CompanyRepository.class));

        assertThrows(AccessDeniedException.class, () -> service.assign(new WorkArrangementRequests.Assignment(
                90L, "WFH", 2L, null, LocalDate.now(), null, null)));
    }

    @Test
    void globalAdminCannotManageTenantWorkPolicy() {
        UserService users = mock(UserService.class);
        User actor = new User();
        actor.setRole(User.Role.GLOBAL_ADMIN);
        when(users.getCurrentUser()).thenReturn(actor);
        WorkArrangementService service = new WorkArrangementService(users, mock(UserRepository.class),
                mock(TenantWorkPolicyRepository.class), mock(OfficeLocationRepository.class),
                mock(CompanyShiftRepository.class), mock(EmployeeWorkAssignmentRepository.class),
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class), mock(com.samayahr.repository.CompanyHolidayRepository.class),
                mock(com.samayahr.repository.CompanyRepository.class));

        assertThrows(AccessDeniedException.class, service::getPolicy);
    }

    @Test
    void companyAdminNeedsExplicitPermissionToChangeWorkSettings() {
        UserService users = mock(UserService.class);
        User actor = new User();
        actor.setRole(User.Role.ADMIN);
        actor.setTenantCode("NORTH");
        actor.setCompanyId(10L);
        when(users.getCurrentUser()).thenReturn(actor);
        WorkArrangementService service = new WorkArrangementService(users, mock(UserRepository.class),
                mock(TenantWorkPolicyRepository.class), mock(OfficeLocationRepository.class),
                mock(CompanyShiftRepository.class), mock(EmployeeWorkAssignmentRepository.class),
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class), mock(com.samayahr.repository.CompanyHolidayRepository.class),
                mock(com.samayahr.repository.CompanyRepository.class));

        assertThrows(AccessDeniedException.class, () -> service.saveOffice(null,
                new WorkArrangementRequests.Office("Office", "Address", BigDecimal.ONE,
                        BigDecimal.ONE, null, 100, false, true)));
    }
}
