package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.dto.response.LoginAccessStatusResponse;
import com.samayahr.entity.EmployeeLoginAccess;
import com.samayahr.service.EmployeeLoginAccessService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/login-access")
@CrossOrigin(origins = "*")
public class EmployeeLoginAccessController {

    private static final Logger log =
            LoggerFactory.getLogger(EmployeeLoginAccessController.class);

    @Autowired
    private EmployeeLoginAccessService loginAccessService;

    // ── GET all employees' status for tenant ─────────────────────────────

    @GetMapping("/tenant")
    public ResponseEntity<ApiResponse<List<LoginAccessStatusResponse>>>
    getTenantStatus(@RequestHeader("X-Tenant-Code") String tenantCode) {
        try {
            List<LoginAccessStatusResponse> list =
                    loginAccessService.getStatusForTenant(tenantCode);
            return ResponseEntity.ok(
                    ApiResponse.success("Login Access Status Fetched", list));
        } catch (Exception e) {
            log.error("Tenant login status request failed; exceptionType={}", e.getClass().getSimpleName());
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    // ── GET single employee status ────────────────────────────────────────

    @GetMapping("/employee/{userId}")
    public ResponseEntity<ApiResponse<LoginAccessStatusResponse>>
    getEmployeeStatus(@PathVariable Long userId,
                      @RequestHeader(value = "X-Tenant-Code",
                                     required = false) String tenantCode) {
        try {
            LoginAccessStatusResponse status =
                    loginAccessService.getStatusForEmployee(userId);
            return ResponseEntity.ok(ApiResponse.success("Status Fetched", status));
        } catch (Exception e) {
            log.error("Employee login status request failed; exceptionType={}", e.getClass().getSimpleName());
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    // ── PUT toggle ELIGIBLE / NOT_ELIGIBLE ────────────────────────────────

    @PutMapping("/employee/{userId}/permission")
    public ResponseEntity<ApiResponse<LoginAccessStatusResponse>>
    updatePermission(@PathVariable Long userId,
                     @RequestHeader(value = "X-Tenant-Code",
                                    required = false) String tenantCode,
                     @RequestBody Map<String, String> body) {
        try {
            String raw = body.getOrDefault("permission", "").trim().toUpperCase();
            log.debug("Updating employee login permission");

            if (raw.isEmpty()) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("'Permission' Is Required. Use Eligible Or Not_Eligible."));
            }

            EmployeeLoginAccess.LoginAccessPermission permission;
            try {
                permission = EmployeeLoginAccess.LoginAccessPermission.valueOf(raw);
            } catch (IllegalArgumentException ex) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error("Invalid Value '" + raw
                                + "'. Use ELIGIBLE or NOT_ELIGIBLE."));
            }

            LoginAccessStatusResponse updated =
                    loginAccessService.updatePermission(userId, permission, tenantCode);

            return ResponseEntity.ok(
                    ApiResponse.success("Permission Updated", updated));

        } catch (Exception e) {
            log.error("Employee login permission request failed; exceptionType={}", e.getClass().getSimpleName());
            // ✅ Returns actual error message to frontend instead of generic 500
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Server Error: " + e.getMessage()));
        }
    }

    // ── POST send credentials email (one-time) ────────────────────────────

    @PostMapping("/employee/{userId}/send-credentials")
    public ResponseEntity<ApiResponse<LoginAccessStatusResponse>>
    sendCredentials(@PathVariable Long userId,
                    @RequestHeader(value = "X-Tenant-Code",
                                   required = false) String tenantCode) {
        try {
            log.debug("Sending employee account setup email");
            LoginAccessStatusResponse result =
                    loginAccessService.sendCredentialsEmail(userId, tenantCode);
            return ResponseEntity.ok(
                    ApiResponse.success("Credentials Sent", result));
        } catch (Exception e) {
            log.error("Employee account setup request failed; exceptionType={}", e.getClass().getSimpleName());
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    // ── POST employee change password ─────────────────────────────────────

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<String>>
    changePassword(@RequestBody Map<String, String> body) {
        try {
            String oldPwd     = body.getOrDefault("oldPassword",     "");
            String newPwd     = body.getOrDefault("newPassword",     "");
            String confirmPwd = body.getOrDefault("confirmPassword", "");

            if (oldPwd.isEmpty() || newPwd.isEmpty() || confirmPwd.isEmpty()) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error(
                                "Oldpassword, Newpassword, Confirmpassword Are All Required."));
            }

            loginAccessService.changePasswordByEmployee(
                    oldPwd, newPwd, confirmPwd);

            return ResponseEntity.ok(ApiResponse.success(
                    "Password Changed. Max 2 Changes Per Month.", null));

        } catch (Exception e) {
            log.error("Employee password change request failed; exceptionType={}", e.getClass().getSimpleName());
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    // ── GET monthly password change summary ───────────────────────────────

    @GetMapping("/password-summary")
    public ResponseEntity<ApiResponse<EmployeeLoginAccessService.PasswordChangeSummary>>
    getPasswordSummary() {
        try {
            EmployeeLoginAccessService.PasswordChangeSummary summary =
                    loginAccessService.getPasswordChangeSummary();
            return ResponseEntity.ok(ApiResponse.success("Summary Fetched", summary));
        } catch (Exception e) {
            log.error("Password summary request failed; exceptionType={}", e.getClass().getSimpleName());
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }
}
