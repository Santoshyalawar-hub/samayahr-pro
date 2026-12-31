package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.HierarchyNode;
import com.samayahr.entity.HierarchyProject;
import com.samayahr.service.HierarchyService;
import com.samayahr.service.UserService;
import com.samayahr.service.ActivityLogService;
import com.samayahr.repository.CompanyRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/hierarchy")
@CrossOrigin(origins = "*")
public class HierarchyController {

    @Autowired
    private HierarchyService hierarchyService;
    @Autowired
    private UserService userService;
    @Autowired
    private ActivityLogService activityLogService;
    @Autowired
    private CompanyRepository companyRepository;

    @ModelAttribute
    public void authorizeTenantScope(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            jakarta.servlet.http.HttpServletRequest request) {
        if (tenantCode == null || tenantCode.isBlank()) return; // Existing handlers return their established 400 response.
        com.samayahr.entity.User actor = userService.getCurrentUser();
        if (actor.getRole() == com.samayahr.entity.User.Role.GLOBAL_ADMIN) return;
        if (!Objects.equals(actor.getTenantCode(), tenantCode))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own company hierarchy");
        boolean write = !"GET".equalsIgnoreCase(request.getMethod());
        if (write && actor.getRole() != com.samayahr.entity.User.Role.ADMIN
                && actor.getRole() != com.samayahr.entity.User.Role.COMPANY_ADMIN
                && actor.getRole() != com.samayahr.entity.User.Role.SUPER_ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Company administrator access is required for hierarchy changes");
    }

    @PutMapping("/employees/{employeeId}/manager")
    public ResponseEntity<ApiResponse<com.samayahr.entity.User>> updateEmployeeManager(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long employeeId,
            @RequestBody Map<String, Object> body) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            Object managerValue = body.get("reportingManagerId");
            Long managerId = managerValue == null ? null : Long.valueOf(managerValue.toString());
            com.samayahr.entity.User updated = hierarchyService.updateReportingManager(tenantCode, employeeId, managerId);
            logHierarchy(tenantCode, "COMPANY_HIERARCHY_MANAGER_UPDATED", "Employee reporting manager updated");
            return ResponseEntity.ok(ApiResponse.success("Reporting Manager Updated", updated));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /* ── GET root (full tree) ── */
    @GetMapping("/root")
    public ResponseEntity<ApiResponse<HierarchyNode>> getRoot(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            HierarchyNode tree = hierarchyService.getTreeForTenant(tenantCode);
            if (tree == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error("No Hierarchy Found For This Tenant"));
            }
            return ResponseEntity.ok(ApiResponse.success("Hierarchy Fetched", tree));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    /* ── POST root (create CEO) ── */
    @PostMapping("/root")
    public ResponseEntity<ApiResponse<HierarchyNode>> createRoot(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @RequestBody Map<String, String> body) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            HierarchyNode node = hierarchyService.createRoot(
                    tenantCode,
                    body.get("name"),
                    body.getOrDefault("role", "CEO"),
                    body.get("designation"),
                    body.get("photo"));
            logHierarchy(tenantCode, "COMPANY_HIERARCHY_ROOT_CREATED", "Company hierarchy root created");
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success("Root Node Created", node));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /* ── POST child under a parent ── */
    @PostMapping("/{parentId}/children")
    public ResponseEntity<ApiResponse<HierarchyNode>> addChild(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long parentId,
            @RequestBody Map<String, String> body) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            HierarchyNode node = hierarchyService.addChild(
                    tenantCode, parentId,
                    body.get("name"),
                    body.get("role"),
                    body.get("designation"),
                    body.get("photo"));
            logHierarchy(tenantCode, "COMPANY_HIERARCHY_NODE_CREATED", "Company hierarchy reporting node added");
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success("Child Node Added", node));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /* ── PUT update node ── */
    @PutMapping("/{nodeId}")
    public ResponseEntity<ApiResponse<HierarchyNode>> updateNode(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long nodeId,
            @RequestBody Map<String, String> body) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            HierarchyNode node = hierarchyService.updateNode(
                    tenantCode, nodeId,
                    body.get("name"),
                    body.get("designation"),
                    body.get("photo"));
            logHierarchy(tenantCode, "COMPANY_HIERARCHY_NODE_UPDATED", "Company hierarchy node updated");
            return ResponseEntity.ok(ApiResponse.success("Node Updated", node));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /* ── DELETE node (and descendants) ── */
    @DeleteMapping("/{nodeId}")
    public ResponseEntity<ApiResponse<String>> deleteNode(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long nodeId) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            hierarchyService.deleteNode(tenantCode, nodeId);
            logHierarchy(tenantCode, "COMPANY_HIERARCHY_NODE_DELETED", "Company hierarchy node and descendants deleted");
            return ResponseEntity.ok(ApiResponse.success("Node Deleted", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    private void logHierarchy(String tenantCode, String eventType, String message) {
        com.samayahr.entity.User actor = userService.getCurrentUser();
        Long companyId = actor.getCompanyId();
        if (companyId == null) companyId = companyRepository.findByTenantCode(tenantCode).map(com.samayahr.entity.Company::getId).orElse(null);
        activityLogService.log(eventType, message, "info", "Company", companyId, tenantCode, actor.getId(), actor.getFullName());
    }

    /* ── GET single node ── */
    @GetMapping("/{nodeId}")
    public ResponseEntity<ApiResponse<HierarchyNode>> getNode(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long nodeId) {
        if (tenantCode == null || tenantCode.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
        }
        return hierarchyService.getNode(tenantCode, nodeId)
                .map(n -> ResponseEntity.ok(ApiResponse.success("Node Fetched", n)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Node Not Found")));
    }

    /* ── POST project for a node ── */
    @PostMapping("/{nodeId}/projects")
    public ResponseEntity<ApiResponse<HierarchyProject>> addProject(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long nodeId,
            @RequestBody Map<String, String> body) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            HierarchyProject project = hierarchyService.addProject(
                    tenantCode, nodeId,
                    body.get("name"),
                    body.get("status"),
                    body.get("due"));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success("Project Added", project));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    /* ── DELETE project ── */
    @DeleteMapping("/projects/{projectId}")
    public ResponseEntity<ApiResponse<String>> deleteProject(
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @PathVariable Long projectId) {
        try {
            if (tenantCode == null || tenantCode.isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("X-Tenant-Code Header Is Required"));
            }
            hierarchyService.deleteProject(tenantCode, projectId);
            return ResponseEntity.ok(ApiResponse.success("Project Deleted", null));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
