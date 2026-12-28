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
import com.samayahr.entity.Reimbursement;
import com.samayahr.entity.TaxDeclaration;
import com.samayahr.entity.User;
import com.samayahr.repository.ReimbursementRepository;
import com.samayahr.repository.TaxDeclarationRepository;
import com.samayahr.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class FinanceServiceTenantScopeTest {
    @Mock ReimbursementRepository reimbursementRepository;
    @Mock TaxDeclarationRepository taxDeclarationRepository;
    @Mock UserRepository userRepository;
    @Mock UserService userService;
    @InjectMocks FinanceService financeService;

    @Test
    void companyAdminListsOnlyTheirCompanyReimbursements() {
        User actor = companyUser(1L, User.Role.SUPER_ADMIN, "NORTH", 10L);
        User northEmployee = companyUser(2L, User.Role.EMPLOYEE, "NORTH", 10L);
        User southEmployee = companyUser(3L, User.Role.EMPLOYEE, "SOUTH", 20L);
        Reimbursement north = reimbursement(11L, 2L);
        Reimbursement south = reimbursement(12L, 3L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(reimbursementRepository.findAll()).thenReturn(List.of(north, south));
        when(userRepository.findByIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(northEmployee));
        when(userRepository.findByIdAndDeletedAtIsNull(3L)).thenReturn(Optional.of(southEmployee));

        assertEquals(List.of(north), financeService.getAllReimbursements());
    }

    @Test
    void companyAdminCannotApproveAnotherCompanyReimbursement() {
        User actor = companyUser(1L, User.Role.ADMIN, "NORTH", 10L);
        Reimbursement south = reimbursement(12L, 3L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(reimbursementRepository.findById(12L)).thenReturn(Optional.of(south));
        when(userRepository.findByIdAndDeletedAtIsNull(3L))
                .thenReturn(Optional.of(companyUser(3L, User.Role.EMPLOYEE, "SOUTH", 20L)));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> financeService.approveReimbursement(12L, 999L));
        verify(reimbursementRepository, never()).save(south);
    }

    @Test
    void companyAdminCannotReadAnotherCompanyTaxDeclaration() {
        User actor = companyUser(1L, User.Role.ADMIN, "NORTH", 10L);
        TaxDeclaration south = new TaxDeclaration();
        south.setId(21L);
        south.setUserId(3L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(taxDeclarationRepository.findAll()).thenReturn(List.of(south));
        when(userRepository.findByIdAndDeletedAtIsNull(3L))
                .thenReturn(Optional.of(companyUser(3L, User.Role.EMPLOYEE, "SOUTH", 20L)));

        assertEquals(List.of(), financeService.getAllTaxDeclarations());
    }

    @Test
    void approvalAttributionUsesAuthenticatedReviewer() {
        User actor = companyUser(1L, User.Role.ADMIN, "NORTH", 10L);
        Reimbursement item = reimbursement(11L, 2L);
        when(userService.getCurrentUser()).thenReturn(actor);
        when(reimbursementRepository.findById(11L)).thenReturn(Optional.of(item));
        when(userRepository.findByIdAndDeletedAtIsNull(2L))
                .thenReturn(Optional.of(companyUser(2L, User.Role.EMPLOYEE, "NORTH", 10L)));
        when(reimbursementRepository.save(item)).thenReturn(item);

        financeService.approveReimbursement(11L, 999L);

        assertEquals(1L, item.getApprovedBy());
    }

    private static Reimbursement reimbursement(Long id, Long userId) {
        Reimbursement item = new Reimbursement();
        item.setId(id);
        item.setUserId(userId);
        return item;
    }

    private static User companyUser(Long id, User.Role role, String tenant, Long companyId) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setTenantCode(tenant);
        user.setCompanyId(companyId);
        return user;
    }
}
