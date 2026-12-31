package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.AuditLog;
import com.samayahr.service.AuditService;
import com.samayahr.entity.User;
import com.samayahr.service.UserService;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@CrossOrigin(origins = "*")
@PreAuthorize("hasAnyAuthority('ADMIN', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'GLOBAL_ADMIN')")
public class AuditController {
    
	@Autowired
    private  AuditService auditService;

    @Autowired
    private UserService userService;
    
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<AuditLog>>> getUserAuditLogs(@PathVariable Long userId) {
        try {
            assertAuditScope(userId);
            List<AuditLog> logs = auditService.getAuditLogsByUser(userId);
            return ResponseEntity.ok(ApiResponse.success("Audit Logs Fetched", logs));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    
    @GetMapping("/performer/{performerId}")
    public ResponseEntity<ApiResponse<List<AuditLog>>> getPerformerAuditLogs(@PathVariable Long performerId) {
        try {
            assertAuditScope(performerId);
            List<AuditLog> logs = auditService.getAuditLogsByPerformer(performerId);
            return ResponseEntity.ok(ApiResponse.success("Audit Logs Fetched", logs));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
    private void assertAuditScope(Long targetUserId) {
        User caller = userService.getCurrentUser();
        if (caller.getRole() == User.Role.GLOBAL_ADMIN) return;
        User target = userService.getUserById(targetUserId);
        boolean sameTenant = java.util.Objects.equals(caller.getTenantCode(), target.getTenantCode());
        boolean sameCompany = java.util.Objects.equals(caller.getCompanyId(), target.getCompanyId());
        if (!sameTenant || !sameCompany)
            throw new org.springframework.security.access.AccessDeniedException("Audit records are outside your company scope");
    }
}
