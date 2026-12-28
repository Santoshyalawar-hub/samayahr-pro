package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.samayahr.entity.Asset;
import com.samayahr.entity.User;
import com.samayahr.repository.AssetRepository;
import com.samayahr.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AssetServiceTenantScopeTest {
    @Mock AssetRepository assetRepository;
    @Mock UserRepository userRepository;
    @Mock UserService userService;
    @InjectMocks AssetService assetService;

    @Test
    void companyAdminListsOnlyAssetsOwnedByTheirCompanyEmployees() {
        User actor = user(1L, User.Role.ADMIN, "NORTH", 10L);
        Asset northAsset = asset(11L, "2");
        Asset southAsset = asset(12L, "3");
        when(userService.getCurrentUser()).thenReturn(actor);
        when(assetRepository.findAll()).thenReturn(List.of(northAsset, southAsset));
        when(userRepository.findByIdAndDeletedAtIsNull(2L))
                .thenReturn(Optional.of(user(2L, User.Role.EMPLOYEE, "NORTH", 10L)));
        when(userRepository.findByIdAndDeletedAtIsNull(3L))
                .thenReturn(Optional.of(user(3L, User.Role.EMPLOYEE, "SOUTH", 20L)));

        assertEquals(List.of(11L), assetService.getAllAssets().stream().map(r -> r.getId()).toList());
    }

    @Test
    void companyAdminCannotDeleteAnotherCompanyAsset() {
        User actor = user(1L, User.Role.ADMIN, "NORTH", 10L);
        Asset southAsset = asset(12L, "3");
        when(userService.getCurrentUser()).thenReturn(actor);
        when(assetRepository.findById(12L)).thenReturn(Optional.of(southAsset));
        when(userRepository.findByIdAndDeletedAtIsNull(3L))
                .thenReturn(Optional.of(user(3L, User.Role.EMPLOYEE, "SOUTH", 20L)));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> assetService.deleteAsset(12L));
        verify(assetRepository, never()).delete(southAsset);
    }

    private static Asset asset(Long id, String employeeId) {
        Asset asset = new Asset();
        asset.setId(id);
        asset.setEmployeeId(employeeId);
        asset.setDateIssued(LocalDate.now());
        asset.setAssetType("laptop");
        asset.setCondition("GOOD");
        return asset;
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
