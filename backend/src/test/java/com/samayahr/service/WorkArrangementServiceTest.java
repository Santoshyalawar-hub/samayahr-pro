package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyShiftRepository;
import com.samayahr.repository.EmployeeWorkAssignmentRepository;
import com.samayahr.repository.OfficeLocationRepository;
import com.samayahr.repository.TenantWorkPolicyRepository;
import com.samayahr.repository.UserRepository;

class WorkArrangementServiceTest {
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
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class), mock(com.samayahr.repository.CompanyHolidayRepository.class));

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
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class), mock(com.samayahr.repository.CompanyHolidayRepository.class));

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
                mock(com.samayahr.repository.WorkArrangementChangeRequestRepository.class), mock(com.samayahr.repository.CompanyHolidayRepository.class));

        assertThrows(AccessDeniedException.class, () -> service.saveOffice(null,
                new WorkArrangementRequests.Office("Office", "Address", BigDecimal.ONE,
                        BigDecimal.ONE, 100, false, true)));
    }
}
