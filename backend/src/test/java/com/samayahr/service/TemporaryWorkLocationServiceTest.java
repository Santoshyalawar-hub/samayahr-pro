package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import com.samayahr.dto.request.TemporaryWorkLocationRequest;
import com.samayahr.entity.User;
import com.samayahr.repository.EmployeeTemporaryWorkLocationRepository;
import com.samayahr.repository.UserRepository;

class TemporaryWorkLocationServiceTest {
    @Test
    void cannotCreateTemporaryLocationForAnotherCompanyEmployee() {
        UserService userService = mock(UserService.class);
        User admin = new User();
        admin.setRole(User.Role.SUPER_ADMIN);
        admin.setTenantCode("NORTH");
        admin.setCompanyId(10L);
        when(userService.getCurrentUser()).thenReturn(admin);
        User employee = new User();
        employee.setRole(User.Role.EMPLOYEE);
        employee.setTenantCode("SOUTH");
        employee.setCompanyId(20L);
        UserRepository users = mock(UserRepository.class);
        when(users.findByIdAndDeletedAtIsNull(99L)).thenReturn(Optional.of(employee));

        TemporaryWorkLocationService service = new TemporaryWorkLocationService(userService, users,
                mock(EmployeeTemporaryWorkLocationRepository.class));
        TemporaryWorkLocationRequest request = request(LocalDate.now(), LocalDate.now());

        assertThrows(AccessDeniedException.class, () -> service.save(99L, null, request));
    }

    @Test
    void rejectsOverlappingTemporaryLocations() {
        UserService userService = mock(UserService.class);
        User admin = new User();
        admin.setId(1L);
        admin.setRole(User.Role.SUPER_ADMIN);
        admin.setTenantCode("NORTH");
        admin.setCompanyId(10L);
        when(userService.getCurrentUser()).thenReturn(admin);
        User employee = new User();
        employee.setId(99L);
        employee.setRole(User.Role.EMPLOYEE);
        employee.setTenantCode("NORTH");
        employee.setCompanyId(10L);
        UserRepository users = mock(UserRepository.class);
        when(users.findByIdAndDeletedAtIsNull(99L)).thenReturn(Optional.of(employee));
        EmployeeTemporaryWorkLocationRepository locations = mock(EmployeeTemporaryWorkLocationRepository.class);
        LocalDate from = LocalDate.of(2026, 12, 30);
        LocalDate to = LocalDate.of(2027, 1, 3);
        when(locations.existsOverlap("NORTH", 10L, 99L, from, to, null)).thenReturn(true);

        TemporaryWorkLocationService service = new TemporaryWorkLocationService(userService, users, locations);

        assertThrows(IllegalArgumentException.class, () -> service.save(99L, null, request(from, to)));
    }

    private static TemporaryWorkLocationRequest request(LocalDate from, LocalDate to) {
        return new TemporaryWorkLocationRequest("Client site", "123 Main Street", BigDecimal.ONE,
                BigDecimal.ONE, 120, from, to, "Temporary project location");
    }
}
