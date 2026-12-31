package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.Policy;
import com.samayahr.service.PolicyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.core.io.ByteArrayResource;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/policies")
@CrossOrigin(origins = "*")
public class PolicyController {

    @Autowired
    private PolicyService policyService;

    /* ── GET all active policies for tenant (optionally filtered by type) ── */
    @GetMapping("/tenant/{tenantCode}")
    public ResponseEntity<ApiResponse<List<Policy>>> getPoliciesByTenant(
            @PathVariable String tenantCode,
            @RequestParam(required = false) String type) {
        try {
            List<Policy> policies = (type != null && !type.isBlank())
                    ? policyService.getPoliciesByTenantAndType(tenantCode, type)
                    : policyService.getPoliciesByTenant(tenantCode);
            return ResponseEntity.ok(ApiResponse.success("Policies Fetched", policies));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Failed To Fetch Policies: " + e.getMessage()));
        }
    }

    /* ── CREATE a new policy (multipart: title, description, tenantCode, companyId, createdBy, file?) ── */
    @PostMapping(consumes = { "multipart/form-data", "application/json", "application/x-www-form-urlencoded" })
    @PreAuthorize("hasAnyAuthority('ADMIN', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Policy>> createPolicy(
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam String tenantCode,
            @RequestParam(required = false) Long          companyId,
            @RequestParam(required = false) Long          createdBy,
            @RequestParam(required = false) String        policyType,
            @RequestParam(required = false) MultipartFile file) {
        try {
            Policy policy = policyService.createPolicy(
                    title, description, tenantCode, companyId, createdBy, policyType, file);
            return ResponseEntity.ok(ApiResponse.success("Policy Created", policy));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Failed To Upload File: " + e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Failed To Create Policy: " + e.getMessage()));
        }
    }

    /* ── GET a single policy by ID ── */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Policy>> getPolicyById(@PathVariable Long id) {
        return policyService.getPolicyById(id)
                .map(p -> ResponseEntity.ok(ApiResponse.success("Policy Found", p)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error("Policy Not Found")));
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<ByteArrayResource> getPolicyFile(@PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean download) {
        try {
            PolicyService.PolicyFile file = policyService.downloadPolicyFile(id);
            MediaType type = MediaType.APPLICATION_OCTET_STREAM;
            try { if (file.fileType() != null) type = MediaType.parseMediaType(file.fileType()); }
            catch (IllegalArgumentException ignored) { }
            String fileName = file.fileName() == null || file.fileName().isBlank() ? "policy-document" : file.fileName().replaceAll("[\\r\\n\\\"]", "_");
            return ResponseEntity.ok().contentType(type)
                    .header(HttpHeaders.CONTENT_DISPOSITION, (download ? "attachment" : "inline") + "; filename=\"" + fileName + "\"")
                    .contentLength(file.bytes().length).body(new ByteArrayResource(file.bytes()));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    /* ── DELETE (soft) a policy ── */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deletePolicy(@PathVariable Long id) {
        try {
            policyService.deletePolicy(id);
            return ResponseEntity.ok(ApiResponse.success("Policy Deleted", null));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Failed To Delete Policy: " + e.getMessage()));
        }
    }

    /* ── GET count of active policies for tenant ── */
    @GetMapping("/tenant/{tenantCode}/count")
    public ResponseEntity<ApiResponse<Long>> countPolicies(@PathVariable String tenantCode) {
        long count = policyService.countByTenant(tenantCode);
        return ResponseEntity.ok(ApiResponse.success("Count Fetched", count));
    }
}
