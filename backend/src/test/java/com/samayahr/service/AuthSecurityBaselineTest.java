package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.samayahr.dto.request.LoginRequest;
import com.samayahr.dto.request.RegisterRequest;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.UserRepository;
import com.samayahr.security.CustomUserDetailsService;
import com.samayahr.util.JwtUtil;

@ExtendWith(MockitoExtension.class)
class AuthSecurityBaselineTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtUtil jwtUtil;
    @Mock private AuthenticationManager authenticationManager;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService();
        ReflectionTestUtils.setField(authService, "userRepository", userRepository);
        ReflectionTestUtils.setField(authService, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(authService, "passwordEncoder", passwordEncoder);
        ReflectionTestUtils.setField(authService, "jwtUtil", jwtUtil);
        ReflectionTestUtils.setField(authService, "authenticationManager", authenticationManager);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void loginAuthenticatesCredentialsAndReturnsTheUsersRoleAndTenant() {
        User user = user(7L, "person@north.test", "NORTH", 70L, User.Role.EMPLOYEE);
        when(userRepository.findByEmail("person@north.test")).thenReturn(Optional.of(user));
        when(jwtUtil.generateToken(any())).thenReturn("test-token");

        LoginRequest request = new LoginRequest();
        request.setEmail("person@north.test");
        request.setPassword("correct-password");

        var response = authService.login(request);

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        assertEquals("EMPLOYEE", response.getRole());
        assertEquals("NORTH", response.getTenantCode());
        assertEquals(70L, response.getCompanyId());
        assertEquals("test-token", response.getToken());
    }

    @Test
    void userDetailsExposeTheStoredRoleAsBothSpringAuthorityForms() {
        User user = user(8L, "admin@north.test", "NORTH", 70L, User.Role.COMPANY_ADMIN);
        CustomUserDetailsService details = new CustomUserDetailsService();
        ReflectionTestUtils.setField(details, "userRepository", userRepository);
        when(userRepository.findByEmail("admin@north.test")).thenReturn(Optional.of(user));

        var loaded = details.loadUserByUsername("admin@north.test");

        assertEquals("admin@north.test", loaded.getUsername());
        org.junit.jupiter.api.Assertions.assertTrue(loaded.getAuthorities().contains(
                new SimpleGrantedAuthority("COMPANY_ADMIN")));
        org.junit.jupiter.api.Assertions.assertTrue(loaded.getAuthorities().contains(
                new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")));
    }

    @Test
    void companyAdminCannotRegisterAnAccountUnderAnotherTenant() {
        User caller = user(9L, "admin@north.test", "NORTH", 70L, User.Role.COMPANY_ADMIN);
        when(userRepository.findByEmail("admin@north.test")).thenReturn(Optional.of(caller));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@north.test", "ignored",
                        java.util.List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))));

        RegisterRequest request = new RegisterRequest();
        request.setFullName("New Employee");
        request.setEmail("new@south.test");
        request.setPassword("valid-password");
        request.setRole("EMPLOYEE");
        request.setTenantCode("SOUTH");

        assertThrows(AccessDeniedException.class, () -> authService.register(request));
    }

    private User user(Long id, String email, String tenant, Long companyId, User.Role role) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setPassword("encoded-password");
        user.setTenantCode(tenant);
        user.setCompanyId(companyId);
        user.setRole(role);
        user.setStatus(User.Status.ACTIVE);
        user.setFullName("Test User");
        return user;
    }
}
