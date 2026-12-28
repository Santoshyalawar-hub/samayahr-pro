package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.samayahr.entity.EmployeeExit;
import com.samayahr.entity.User;
import com.samayahr.repository.EmployeeExitRepository;
import com.samayahr.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class EmployeeExitServiceTenantScopeTest {
    @Mock EmployeeExitRepository exitRepository;
    @Mock UserService userService;
    @Mock UserRepository userRepository;
    @InjectMocks EmployeeExitService exitService;

    @Test
    void exitListOnlyIncludesEmployeesInAuthenticatedCompany() {
        User actor = user(1L, User.Role.ADMIN, "NORTH", 10L);
        EmployeeExit north = exit(11L, 2L, "NORTH", 10L);
        EmployeeExit south = exit(12L, 3L, "SOUTH", 20L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(exitRepository.findByTenantCodeOrderByAppliedOnDesc("NORTH")).thenReturn(List.of(north, south));
        when(userRepository.findByIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(user(2L, User.Role.EMPLOYEE, "NORTH", 10L)));
        when(userRepository.findByIdAndDeletedAtIsNull(3L)).thenReturn(Optional.of(user(3L, User.Role.EMPLOYEE, "SOUTH", 20L)));

        assertEquals(List.of(north), exitService.getAllByTenant("NORTH"));
    }

    @Test
    void exitListRejectsClientSuppliedForeignTenant() {
        when(userService.getCurrentUser()).thenReturn(user(1L, User.Role.ADMIN, "NORTH", 10L));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> exitService.getAllByTenant("SOUTH"));
    }

    @Test
    void reviewerCannotApproveExitRequestFromAnotherCompany() {
        User actor = user(1L, User.Role.ADMIN, "NORTH", 10L);
        EmployeeExit south = exit(12L, 3L, "SOUTH", 20L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(exitRepository.findById(12L)).thenReturn(Optional.of(south));
        when(userRepository.findByIdAndDeletedAtIsNull(3L)).thenReturn(Optional.of(user(3L, User.Role.EMPLOYEE, "SOUTH", 20L)));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> exitService.approve(12L, java.util.Map.of()));
        verify(exitRepository, never()).save(south);
    }

    private static EmployeeExit exit(Long id, Long userId, String tenant, Long companyId) {
        EmployeeExit exit = new EmployeeExit();
        exit.setId(id);
        exit.setUserId(userId);
        exit.setTenantCode(tenant);
        exit.setCompanyId(companyId);
        exit.setStatus(EmployeeExit.ExitStatus.PENDING);
        return exit;
    }

    private static User user(Long id, User.Role role, String tenant, Long companyId) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setTenantCode(tenant);
        user.setCompanyId(companyId);
        return user;
    }
}
