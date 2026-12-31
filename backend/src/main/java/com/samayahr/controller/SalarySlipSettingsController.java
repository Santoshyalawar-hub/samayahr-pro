package com.samayahr.controller;


import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.AccessDeniedException;

import com.samayahr.entity.SalarySlipSettings;
import com.samayahr.service.Salaryslipsettingsservice;
import com.samayahr.service.UserService;
import com.samayahr.entity.User;

@RestController
@RequestMapping("/api/salary-slip-settings")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class SalarySlipSettingsController {

    @Autowired
    private Salaryslipsettingsservice service;

    @Autowired
    private UserService userService;

    @GetMapping("/global-defaults")
    public ResponseEntity<Map<String, Object>> getGlobalDefaults() {
        Map<String, Object> response = new HashMap<>();
        try {
            requirePlatformAdmin(userService.getCurrentUser());
            response.put("success", true);
            response.put("data", service.getGlobalDefaults());
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PutMapping("/global-defaults")
    public ResponseEntity<Map<String, Object>> updateGlobalDefaults(@RequestBody SalarySlipSettings settings) {
        Map<String, Object> response = new HashMap<>();
        try {
            requirePlatformAdmin(userService.getCurrentUser());
            settings.setTenantCode(Salaryslipsettingsservice.GLOBAL_DEFAULTS_TENANT);
            response.put("success", true);
            response.put("message", "Global salary slip defaults saved successfully");
            response.put("data", service.saveSettings(settings));
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    /**
     * GET /api/salary-slip-settings/{tenantCode}
     * Used by the employee Finance Hub to fetch settings before generating the PDF.
     */
    @GetMapping("/{tenantCode}")
    public ResponseEntity<Map<String, Object>> getSettings(@PathVariable String tenantCode) {
        Map<String, Object> response = new HashMap<>();
        try {
            User actor = userService.getCurrentUser();
            requireTenantRead(actor, tenantCode);
            SalarySlipSettings settings = service.getByTenantCode(tenantCode);
            response.put("success", true);
            response.put("data", settings);
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * PUT /api/salary-slip-settings/{tenantCode}
     * Global Admin or Company Admin can update salary slip settings.
     */
    @PutMapping("/{tenantCode}")
    public ResponseEntity<Map<String, Object>> updateSettings(
            @PathVariable String tenantCode,
            @RequestBody SalarySlipSettings settings) {
        Map<String, Object> response = new HashMap<>();
        try {
            User actor = userService.getCurrentUser();
            requireTenantWrite(actor, tenantCode);
            settings.setTenantCode(tenantCode);
            SalarySlipSettings saved = service.saveSettings(settings);
            response.put("success", true);
            response.put("message", "Settings saved successfully");
            response.put("data", saved);
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    /**
     * POST /api/salary-slip-settings
     * Create settings (called during company registration step 5).
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> createSettings(@RequestBody SalarySlipSettings settings) {
        Map<String, Object> response = new HashMap<>();
        try {
            User actor = userService.getCurrentUser();
            requireTenantWrite(actor, settings.getTenantCode());
            SalarySlipSettings saved = service.saveSettings(settings);
            response.put("success", true);
            response.put("message", "Salary slip settings created successfully");
            response.put("data", saved);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (AccessDeniedException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    private void requireTenantRead(User actor, String tenantCode) {
        if (isPlatformAdmin(actor)) return;
        if (actor.getTenantCode() == null || !actor.getTenantCode().equals(tenantCode))
            throw new AccessDeniedException("You can only view salary slip settings for your own tenant");
    }

    private void requireTenantWrite(User actor, String tenantCode) {
        if (isPlatformAdmin(actor)) return;
        if (actor.getRole() != User.Role.COMPANY_ADMIN && actor.getRole() != User.Role.ADMIN)
            throw new AccessDeniedException("Company administrator access is required to update salary slip settings");
        if (actor.getTenantCode() == null || !actor.getTenantCode().equals(tenantCode))
            throw new AccessDeniedException("You can only update salary slip settings for your own tenant");
    }

    private boolean isPlatformAdmin(User actor) {
        return actor.getRole() == User.Role.GLOBAL_ADMIN || actor.getRole() == User.Role.SUPER_ADMIN;
    }

    private void requirePlatformAdmin(User actor) {
        if (!isPlatformAdmin(actor)) throw new AccessDeniedException("Global Admin access is required");
    }
}
