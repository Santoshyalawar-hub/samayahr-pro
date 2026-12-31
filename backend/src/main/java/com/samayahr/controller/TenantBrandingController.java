package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.Company;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.service.UserService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated tenant branding derived exclusively from the JWT user's tenant. */
@RestController
public class TenantBrandingController {
    private final UserService users;
    private final CompanyRepository companies;

    public TenantBrandingController(UserService users, CompanyRepository companies) {
        this.users = users;
        this.companies = companies;
    }

    @GetMapping("/api/tenant/branding")
    public ResponseEntity<ApiResponse<Map<String, Object>>> currentTenantBranding() {
        User user = users.getCurrentUser();
        if (user.getRole() == User.Role.GLOBAL_ADMIN || user.getTenantCode() == null || user.getTenantCode().isBlank())
            return ResponseEntity.badRequest().body(ApiResponse.error("This Account Has No Tenant Branding Context"));
        Company company = user.getCompanyId() == null
                ? companies.findByTenantCode(user.getTenantCode()).orElse(null)
                : companies.findById(user.getCompanyId()).filter(row -> user.getTenantCode().equals(row.getTenantCode())).orElse(null);
        if (company == null) return ResponseEntity.notFound().build();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("companyId", company.getId());
        data.put("tenantCode", company.getTenantCode());
        data.put("name", company.getDisplayName() == null ? company.getLegalName() : company.getDisplayName());
        data.put("legalName", company.getLegalName());
        data.put("logoUrl", company.getLogoUrl());
        return ResponseEntity.ok(ApiResponse.success("Tenant Branding Fetched", data));
    }
}
