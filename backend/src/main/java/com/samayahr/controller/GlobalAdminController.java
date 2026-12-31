package com.samayahr.controller;

import com.samayahr.dto.request.GlobalAdminRequest;
import com.samayahr.dto.response.ApiResponse;
import com.samayahr.dto.response.AuthResponse;
import com.samayahr.entity.Ticket;
import com.samayahr.entity.User;
import com.samayahr.entity.Company;
import com.samayahr.service.CompanyService;
import com.samayahr.repository.TicketRepository;
import com.samayahr.service.GlobalAdminService;
import com.samayahr.service.UserService;
import com.samayahr.service.ActivityLogService;
import com.samayahr.service.WorkArrangementService;
import com.samayahr.dto.request.WorkArrangementRequests;
import com.samayahr.entity.OfficeLocation;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

@RestController
@RequestMapping("/api/global-admin")
@CrossOrigin(origins = "*")
public class GlobalAdminController {

    @Autowired
    private GlobalAdminService globalAdminService;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private CompanyService companyService;

    @Autowired
    private ActivityLogService activityLogService;

    @Autowired
    private WorkArrangementService workArrangementService;

    @GetMapping("/companies/{companyId}/geofence")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCompanyGeofence(@PathVariable Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Company Geo-Fencing Settings Fetched",
                workArrangementService.geofenceForGlobalAdmin(companyId)));
    }

    @PutMapping("/companies/{companyId}/geofence")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> saveCompanyGeofence(@PathVariable Long companyId,
            @Valid @RequestBody WorkArrangementRequests.CompanyGeofence request) {
        return ResponseEntity.ok(ApiResponse.success("Company Geo-Fencing Settings Saved",
                workArrangementService.saveGeofenceForGlobalAdmin(companyId, request)));
    }

    @GetMapping("/companies/{companyId}/work-modes")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCompanyWorkModes(@PathVariable Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Company Work Modes Fetched",
                workArrangementService.workModesForGlobalAdmin(companyId)));
    }

    @PutMapping("/companies/{companyId}/work-modes")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> saveCompanyWorkModes(@PathVariable Long companyId,
            @Valid @RequestBody WorkArrangementRequests.CompanyWorkModes request) {
        return ResponseEntity.ok(ApiResponse.success("Company Work Modes Saved",
                workArrangementService.saveWorkModesForGlobalAdmin(companyId, request)));
    }

    @GetMapping("/companies/{companyId}/offices")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<List<OfficeLocation>>> getCompanyOffices(@PathVariable Long companyId) {
        return ResponseEntity.ok(ApiResponse.success("Company Office Locations Fetched",
                workArrangementService.officesForGlobalAdmin(companyId)));
    }

    @PostMapping("/companies/{companyId}/offices")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<OfficeLocation>> createCompanyOffice(@PathVariable Long companyId,
            @Valid @RequestBody WorkArrangementRequests.Office request) {
        return ResponseEntity.ok(ApiResponse.success("Company Office Location Created",
                workArrangementService.saveOfficeForGlobalAdmin(companyId, null, request)));
    }

    @PutMapping("/companies/{companyId}/offices/{officeId}")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<OfficeLocation>> updateCompanyOffice(@PathVariable Long companyId,
            @PathVariable Long officeId, @Valid @RequestBody WorkArrangementRequests.Office request) {
        return ResponseEntity.ok(ApiResponse.success("Company Office Location Updated",
                workArrangementService.saveOfficeForGlobalAdmin(companyId, officeId, request)));
    }

    @DeleteMapping("/companies/{companyId}/offices/{officeId}")
    @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteCompanyOffice(@PathVariable Long companyId, @PathVariable Long officeId) {
        workArrangementService.deleteOfficeForGlobalAdmin(companyId, officeId);
        return ResponseEntity.ok(ApiResponse.success("Company Office Location Removed", null));
    }

    /**
     * POST /api/global-admin/create
     * Creates a new Global Admin from request body.
     * Secured by a secret key in the request to prevent public misuse.
     */
    @PostMapping("/create")
    public ResponseEntity<ApiResponse<AuthResponse>> createGlobalAdmin(
            @RequestBody GlobalAdminRequest request) {
        try {
            AuthResponse response = globalAdminService.createGlobalAdmin(request);
            return ResponseEntity.ok(ApiResponse.success("Global Admin Created Successfully", response));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /**
     * GET /api/global-admin/exists
     * Check if any global admin exists (useful for first-time setup UI).
     */
    @GetMapping("/exists")
    public ResponseEntity<ApiResponse<Boolean>> globalAdminExists() {
        boolean exists = globalAdminService.globalAdminExists();
        return ResponseEntity.ok(ApiResponse.success("Checked", exists));
    }

    /**
     * GET /api/global-admin/tickets
     * Returns all tickets across all companies (global admin view).
     */
    @GetMapping("/tickets")
    public ResponseEntity<ApiResponse<List<Ticket>>> getAllTickets(@RequestParam(required = false) Long companyId) {
        try {
            List<Ticket> tickets;
            if (companyId == null) {
                tickets = ticketRepository.findAllByOrderByCreatedAtDesc();
            } else {
                Company company = companyService.getById(companyId);
                tickets = ticketRepository.findAllByTenantCompany(company.getTenantCode(), company.getId());
            }
            return ResponseEntity.ok(ApiResponse.success("All Tickets Fetched", tickets));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getUserDirectory(@RequestParam(required = false) Long companyId) {
        try {
            List<Map<String, Object>> users = userService.getGlobalAdminUserDirectory().stream()
                    .filter(user -> companyId == null || companyId.equals(user.getCompanyId()))
                    .map(this::toUserDirectoryEntry).toList();
            return ResponseEntity.ok(ApiResponse.success("Platform Users Fetched", users));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/companies/{companyId}/employees")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getCompanyEmployees(@PathVariable Long companyId) {
        try {
            Company company = companyService.getById(companyId);
            List<Map<String, Object>> employees = userService
                    .getEmployeesForGlobalAdminCompany(company.getTenantCode(), company.getId())
                    .stream().map(user -> {
                        Map<String, Object> entry = new LinkedHashMap<>();
                        entry.put("id", user.getId());
                        entry.put("employeeId", user.getEmployeeId());
                        entry.put("name", user.getFullName());
                        entry.put("email", user.getEmail());
                        entry.put("department", user.getDepartment());
                        entry.put("position", user.getPosition());
                        entry.put("status", user.getStatus() == null ? null : user.getStatus().name());
                        entry.put("tenantCode", user.getTenantCode());
                        entry.put("companyId", user.getCompanyId());
                        return entry;
                    }).toList();
            return ResponseEntity.ok(ApiResponse.success("Company Employees Fetched", employees));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PatchMapping("/companies/{companyId}/employees/{userId}/department")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateEmployeeDepartment(
            @PathVariable Long companyId, @PathVariable Long userId, @RequestBody Map<String, String> body) {
        try {
            Company company = companyService.getById(companyId);
            User target = userService.getUserById(userId);
            if (!company.getId().equals(target.getCompanyId()) || !company.getTenantCode().equals(target.getTenantCode()))
                throw new org.springframework.security.access.AccessDeniedException("Employee is outside the selected company");
            String department = body.getOrDefault("department", "").trim();
            if (department.length() > 100) throw new IllegalArgumentException("Department must be 100 characters or fewer");
            User changes = new User();
            changes.setDepartment(department);
            User updated = userService.updateUser(userId, changes);
            User actor = userService.getCurrentUser();
            activityLogService.log("COMPANY_EMPLOYEE_DEPARTMENT_UPDATED", "Department updated for employee " + updated.getFullName(),
                    "info", "Company", company.getId(), company.getTenantCode(), actor.getId(), actor.getFullName());
            return ResponseEntity.ok(ApiResponse.success("Employee Department Updated", toUserDirectoryEntry(updated)));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateUserStatus(
            @PathVariable Long id, @RequestBody Map<String, String> body,
            org.springframework.security.core.Authentication authentication) {
        try {
            User.Status nextStatus = User.Status.valueOf(body.getOrDefault("status", "").trim().toUpperCase());
            User target = userService.getUserById(id);
            if (target.getRole() == User.Role.GLOBAL_ADMIN && nextStatus != User.Status.ACTIVE) {
                if (target.getEmail().equalsIgnoreCase(authentication.getName()))
                    throw new IllegalArgumentException("You cannot deactivate your own Global Admin account");
                long activeGlobalAdmins = userService.getGlobalAdminUserDirectory().stream()
                        .filter(user -> user.getRole() == User.Role.GLOBAL_ADMIN && user.getStatus() == User.Status.ACTIVE)
                        .count();
                if (activeGlobalAdmins <= 1)
                    throw new IllegalArgumentException("The last active Global Admin account cannot be deactivated");
            }
            User changes = new User();
            changes.setStatus(nextStatus);
            User updated = userService.updateUser(id, changes);
            return ResponseEntity.ok(ApiResponse.success("User Status Updated", toUserDirectoryEntry(updated)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    private Map<String, Object> toUserDirectoryEntry(User user) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", user.getId());
        entry.put("name", user.getFullName());
        entry.put("email", user.getEmail());
        entry.put("role", user.getRole() == null ? null : user.getRole().name());
        entry.put("status", user.getStatus() == null ? null : user.getStatus().name());
        entry.put("tenantCode", user.getTenantCode());
        entry.put("companyId", user.getCompanyId());
        entry.put("companyName", user.getCompanyName());
        entry.put("department", user.getDepartment());
        entry.put("createdAt", user.getCreatedAt());
        entry.put("lastLoginAt", user.getLastLoginAt());
        return entry;
    }
}
