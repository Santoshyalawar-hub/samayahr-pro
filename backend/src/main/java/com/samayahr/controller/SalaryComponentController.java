package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.EmployeeSalaryComponent;
import com.samayahr.entity.SalaryRevisionHistory;
import com.samayahr.entity.User;
import com.samayahr.repository.EmployeeSalaryComponentRepository;
import com.samayahr.repository.SalaryRevisionHistoryRepository;
import com.samayahr.repository.UserRepository;
import com.samayahr.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Manage dynamic salary components per employee.
 * All routes are tenant-scoped via X-Tenant-Code header.
 */
@RestController
@RequestMapping("/api/salary-components")
@CrossOrigin(origins = "*")
@PreAuthorize("hasAnyAuthority('ADMIN', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'GLOBAL_ADMIN')")
public class SalaryComponentController {

    @Autowired
    private EmployeeSalaryComponentRepository componentRepo;

    @Autowired
    private SalaryRevisionHistoryRepository revisionRepo;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    /** Get all components (active + inactive) for an employee */
    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<ApiResponse<List<EmployeeSalaryComponent>>> getComponents(
            @PathVariable Long employeeId,
            @RequestHeader("X-Tenant-Code") String tenantCode) {
        try {
            validateEmployeeScope(employeeId, tenantCode);
            List<EmployeeSalaryComponent> list =
                    componentRepo.findByEmployeeIdAndTenantCodeOrderByDisplayOrderAscIdAsc(
                            employeeId, tenantCode);
            return ResponseEntity.ok(ApiResponse.success("Components Fetched", list));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /** Get only ACTIVE components for an employee */
    @GetMapping("/employee/{employeeId}/active")
    public ResponseEntity<ApiResponse<List<EmployeeSalaryComponent>>> getActiveComponents(
            @PathVariable Long employeeId,
            @RequestHeader("X-Tenant-Code") String tenantCode) {
        try {
            validateEmployeeScope(employeeId, tenantCode);
            List<EmployeeSalaryComponent> list =
                    componentRepo.findByEmployeeIdAndTenantCodeAndIsActiveTrueOrderByDisplayOrderAscIdAsc(
                            employeeId, tenantCode);
            return ResponseEntity.ok(ApiResponse.success("Active Components Fetched", list));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /**
     * Bulk save/replace all components for an employee (idempotent upsert).
     * Records a SalaryRevisionHistory row for each component that changed.
     * The acting user for revision audit is resolved from the authenticated session.
     */
    @PostMapping("/employee/{employeeId}/bulk")
    @Transactional
    public ResponseEntity<ApiResponse<List<EmployeeSalaryComponent>>> bulkSave(
            @PathVariable Long employeeId,
            @RequestHeader("X-Tenant-Code") String tenantCode,
            @RequestBody List<Map<String, Object>> components) {
        try {
            User actor = validateEmployeeScope(employeeId, tenantCode);
            User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId)
                    .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
            if (components == null) {
                throw new IllegalArgumentException("Salary components are required");
            }
            // Snapshot existing components before deletion (keyed by componentKey)
            List<EmployeeSalaryComponent> existing =
                    componentRepo.findByEmployeeIdAndTenantCodeOrderByDisplayOrderAscIdAsc(employeeId, tenantCode);
            Map<String, EmployeeSalaryComponent> prevMap = new HashMap<>();
            for (EmployeeSalaryComponent e : existing) {
                prevMap.put(e.getComponentKey(), e);
            }

            List<EmployeeSalaryComponent> saved = new ArrayList<>();
            List<SalaryRevisionHistory> revisions = new ArrayList<>();
            LocalDate today = LocalDate.now();

            for (int i = 0; i < components.size(); i++) {
                Map<String, Object> c = components.get(i);
                EmployeeSalaryComponent comp = new EmployeeSalaryComponent();
                comp.setEmployeeId(employeeId);
                comp.setTenantCode(tenantCode);
                comp.setCompanyId(employee.getCompanyId());
                comp.setComponentName(str(c.get("componentName")));
                comp.setComponentKey(str(c.get("componentKey")));
                if (comp.getComponentName().isBlank() || comp.getComponentKey().isBlank()) {
                    throw new IllegalArgumentException("Each salary component needs a name and key");
                }
                comp.setComponentType(parseType(str(c.get("componentType"))));
                comp.setAmount(parseBD(c.get("amount")));
                comp.setIsActive(parseBool(c.get("isActive")));
                comp.setDisplayOrder(i);
                saved.add(comp);

                // Diff against previous snapshot
                EmployeeSalaryComponent prev = prevMap.get(comp.getComponentKey());
                String reason = buildChangeReason(prev, comp);
                if (reason != null) {
                    SalaryRevisionHistory rev = new SalaryRevisionHistory();
                    rev.setEmployeeId(employeeId);
                    rev.setTenantCode(tenantCode);
                    rev.setComponentKey(comp.getComponentKey());
                    rev.setComponentName(comp.getComponentName());
                    rev.setComponentType(comp.getComponentType());
                    rev.setOldAmount(prev != null ? prev.getAmount() : null);
                    rev.setNewAmount(comp.getAmount());
                    rev.setOldActive(prev != null ? prev.getIsActive() : null);
                    rev.setNewActive(comp.getIsActive());
                    rev.setChangeReason(reason);
                    rev.setEffectiveDate(today);
                    rev.setChangedBy(actor.getId());
                    revisions.add(rev);
                }
            }

            componentRepo.deleteByEmployeeIdAndTenantCode(employeeId, tenantCode);
            List<EmployeeSalaryComponent> result = componentRepo.saveAll(saved);
            if (!revisions.isEmpty()) {
                revisionRepo.saveAll(revisions);
            }
            return ResponseEntity.ok(ApiResponse.success("Components Saved", result));
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /** Toggle active status of a single component */
    @PatchMapping("/{id}/toggle")
    @Transactional
    public ResponseEntity<ApiResponse<EmployeeSalaryComponent>> toggle(
            @PathVariable Long id,
            @RequestHeader("X-Tenant-Code") String tenantCode) {
        try {
            EmployeeSalaryComponent comp = componentRepo.findById(id)
                    .orElseThrow(() -> new RuntimeException("Component not found"));
            User actor = validateEmployeeScope(comp.getEmployeeId(), tenantCode);
            if (!tenantCode.equals(comp.getTenantCode())) throw new AccessDeniedException("Access denied");
            boolean wasActive = Boolean.TRUE.equals(comp.getIsActive());
            comp.setIsActive(!wasActive);
            EmployeeSalaryComponent saved = componentRepo.save(comp);

            SalaryRevisionHistory rev = new SalaryRevisionHistory();
            rev.setEmployeeId(comp.getEmployeeId());
            rev.setTenantCode(tenantCode);
            rev.setComponentKey(comp.getComponentKey());
            rev.setComponentName(comp.getComponentName());
            rev.setComponentType(comp.getComponentType());
            rev.setOldAmount(comp.getAmount());
            rev.setNewAmount(comp.getAmount());
            rev.setOldActive(wasActive);
            rev.setNewActive(!wasActive);
            rev.setChangeReason(wasActive ? "Deactivated" : "Activated");
            rev.setEffectiveDate(LocalDate.now());
            rev.setChangedBy(actor.getId());
            revisionRepo.save(rev);

            return ResponseEntity.ok(ApiResponse.success("Toggled", saved));
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /** Update amount of a single component */
    @PatchMapping("/{id}/amount")
    @Transactional
    public ResponseEntity<ApiResponse<EmployeeSalaryComponent>> updateAmount(
            @PathVariable Long id,
            @RequestHeader("X-Tenant-Code") String tenantCode,
            @RequestBody Map<String, Object> body) {
        try {
            EmployeeSalaryComponent comp = componentRepo.findById(id)
                    .orElseThrow(() -> new RuntimeException("Component not found"));
            User actor = validateEmployeeScope(comp.getEmployeeId(), tenantCode);
            if (!tenantCode.equals(comp.getTenantCode())) throw new AccessDeniedException("Access denied");
            BigDecimal oldAmount = comp.getAmount();
            BigDecimal newAmount = parseBD(body.get("amount"));
            comp.setAmount(newAmount);
            EmployeeSalaryComponent saved = componentRepo.save(comp);

            if (oldAmount.compareTo(newAmount) != 0) {
                SalaryRevisionHistory rev = new SalaryRevisionHistory();
                rev.setEmployeeId(comp.getEmployeeId());
                rev.setTenantCode(tenantCode);
                rev.setComponentKey(comp.getComponentKey());
                rev.setComponentName(comp.getComponentName());
                rev.setComponentType(comp.getComponentType());
                rev.setOldAmount(oldAmount);
                rev.setNewAmount(newAmount);
                rev.setOldActive(comp.getIsActive());
                rev.setNewActive(comp.getIsActive());
                rev.setChangeReason("Amount changed");
                rev.setEffectiveDate(LocalDate.now());
            rev.setChangedBy(actor.getId());
                revisionRepo.save(rev);
            }

            return ResponseEntity.ok(ApiResponse.success("Amount Updated", saved));
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /** Salary revision history for an employee (newest first) */
    @GetMapping("/employee/{employeeId}/history")
    public ResponseEntity<ApiResponse<List<SalaryRevisionHistory>>> getHistory(
            @PathVariable Long employeeId,
            @RequestHeader("X-Tenant-Code") String tenantCode,
            @RequestParam(required = false) String componentKey) {
        try {
            validateEmployeeScope(employeeId, tenantCode);
            List<SalaryRevisionHistory> list = componentKey != null && !componentKey.isBlank()
                    ? revisionRepo.findByEmployeeIdAndTenantCodeAndComponentKeyOrderByEffectiveDateDescCreatedAtDesc(
                            employeeId, tenantCode, componentKey)
                    : revisionRepo.findByEmployeeIdAndTenantCodeOrderByEffectiveDateDescCreatedAtDesc(
                            employeeId, tenantCode);
            return ResponseEntity.ok(ApiResponse.success("Revision History Fetched", list));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    private User validateEmployeeScope(Long employeeId, String tenantCode) {
        if (tenantCode == null || tenantCode.isBlank()) {
            throw new IllegalArgumentException("Tenant code is required");
        }
        User actor = userService.getCurrentUser();
        User employee = userRepository.findByIdAndDeletedAtIsNull(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (!tenantCode.equals(employee.getTenantCode())) {
            throw new AccessDeniedException("Employee does not belong to the requested tenant");
        }
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return actor;
        if (!tenantCode.equals(actor.getTenantCode())
                || actor.getCompanyId() == null
                || !actor.getCompanyId().equals(employee.getCompanyId())) {
            throw new AccessDeniedException("Salary data is limited to your company");
        }
        return actor;
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /**
     * Returns a human-readable reason string if the component changed, null if unchanged / new with no notable change.
     */
    private String buildChangeReason(EmployeeSalaryComponent prev, EmployeeSalaryComponent next) {
        if (prev == null) {
            // New component — only record if it is active (i.e. actually being added)
            return Boolean.TRUE.equals(next.getIsActive()) ? "Added" : null;
        }
        boolean amountChanged = prev.getAmount().compareTo(next.getAmount()) != 0;
        boolean activeChanged = !Boolean.valueOf(prev.getIsActive()).equals(next.getIsActive());
        if (amountChanged && activeChanged) return "Amount changed & " + (next.getIsActive() ? "Activated" : "Deactivated");
        if (amountChanged) return "Amount changed";
        if (activeChanged) return next.getIsActive() ? "Activated" : "Deactivated";
        return null; // no change
    }

    private String str(Object v) {
        return v != null ? v.toString().trim() : "";
    }

    private BigDecimal parseBD(Object v) {
        if (v == null) throw new IllegalArgumentException("Salary component amount is required");
        final BigDecimal amount;
        try { amount = new BigDecimal(v.toString()); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("Salary component amount must be numeric");
        }
        if (amount.signum() < 0) throw new IllegalArgumentException("Salary component amount cannot be negative");
        return amount;
    }

    private boolean parseBool(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        return Boolean.parseBoolean(v.toString());
    }

    private EmployeeSalaryComponent.ComponentType parseType(String s) {
        if (s == null) return EmployeeSalaryComponent.ComponentType.EARNING;
        try { return EmployeeSalaryComponent.ComponentType.valueOf(s.toUpperCase()); }
        catch (IllegalArgumentException e) {
            return EmployeeSalaryComponent.ComponentType.EARNING;
        }
    }
}
