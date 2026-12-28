package com.samayahr.service;

import com.samayahr.entity.HierarchyNode;
import com.samayahr.entity.HierarchyProject;
import com.samayahr.repository.HierarchyNodeRepository;
import com.samayahr.repository.HierarchyProjectRepository;
import com.samayahr.repository.UserRepository;
import com.samayahr.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class HierarchyService {

    @Autowired
    private HierarchyNodeRepository nodeRepo;

    @Autowired
    private HierarchyProjectRepository projectRepo;

    @Autowired
    private UserRepository userRepo;

    /* ── Build full tree for tenant ── */
    @Transactional(readOnly = true)
    public HierarchyNode getTreeForTenant(String tenantCode) {
        requireTenantAccess(tenantCode, false);
        List<User> employees = userRepo.findByTenantCodeAndDeletedAtIsNull(tenantCode).stream()
                .filter(user -> user.getRole() == User.Role.EMPLOYEE
                        || user.getRole() == User.Role.ADMIN
                        || user.getRole() == User.Role.COMPANY_ADMIN)
                .toList();
        if (!employees.isEmpty()) return buildEmployeeTree(employees);

        List<HierarchyNode> all = nodeRepo.findAllByTenantCode(tenantCode);
        if (all.isEmpty()) return null;

        // Index by id
        Map<Long, HierarchyNode> byId = all.stream()
                .collect(Collectors.toMap(HierarchyNode::getId, n -> {
                    n.setChildren(new ArrayList<>());
                    return n;
                }));

        HierarchyNode root = null;
        for (HierarchyNode node : all) {
            if (node.getParentId() == null) {
                root = node;
            } else {
                HierarchyNode parent = byId.get(node.getParentId());
                if (parent != null) parent.getChildren().add(node);
            }
        }
        return root;
    }

    private HierarchyNode buildEmployeeTree(List<User> employees) {
        Map<Long, User> usersById = employees.stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        Map<Long, HierarchyNode> nodesById = employees.stream().collect(Collectors.toMap(
                User::getId,
                user -> {
                    HierarchyNode node = new HierarchyNode();
                    node.setId(user.getId());
                    node.setUserId(user.getId());
                    node.setEmployeeRecord(true);
                    node.setName(user.getFullName());
                    node.setEmployeeId(user.getEmployeeId());
                    node.setRole(user.getRole() == null ? "EMPLOYEE" : user.getRole().name());
                    node.setDesignation(user.getPosition());
                    node.setDepartment(user.getDepartment());
                    node.setPhoto(user.getProfilePhotoUrl());
                    node.setParentId(user.getReportingManagerId());
                    node.setChildren(new ArrayList<>());
                    return node;
                }));

        List<HierarchyNode> roots = new ArrayList<>();
        for (User employee : employees) {
            HierarchyNode node = nodesById.get(employee.getId());
            Long managerId = employee.getReportingManagerId();
            if (managerId == null || managerId.equals(employee.getId())
                    || !usersById.containsKey(managerId) || hasReportingCycle(employee, usersById)) {
                node.setParentId(null);
                roots.add(node);
            } else {
                nodesById.get(managerId).getChildren().add(node);
            }
        }
        if (roots.size() == 1) return roots.get(0);

        HierarchyNode companyRoot = new HierarchyNode();
        companyRoot.setId(0L);
        companyRoot.setName(employees.get(0).getCompanyName() == null
                ? "Company" : employees.get(0).getCompanyName());
        companyRoot.setRole("COMPANY");
        companyRoot.setChildren(roots);
        return companyRoot;
    }

    private boolean hasReportingCycle(User employee, Map<Long, User> usersById) {
        java.util.Set<Long> visited = new java.util.HashSet<>();
        Long managerId = employee.getReportingManagerId();
        while (managerId != null && usersById.containsKey(managerId)) {
            if (!visited.add(managerId) || managerId.equals(employee.getId())) return true;
            User manager = usersById.get(managerId);
            managerId = manager == null ? null : manager.getReportingManagerId();
        }
        return false;
    }

    /* ── Create root (CEO) ── */
    @Transactional
    public HierarchyNode createRoot(String tenantCode, String name, String role, String designation, String photo) {
        requireTenantAccess(tenantCode, true);
        if (nodeRepo.findByParentIdIsNullAndTenantCode(tenantCode).isPresent()) {
            throw new RuntimeException("Root node already exists for this tenant");
        }
        HierarchyNode node = new HierarchyNode();
        node.setTenantCode(tenantCode);
        node.setParentId(null);
        node.setName(name);
        node.setRole(role != null ? role : "CEO");
        node.setDesignation(designation);
        node.setPhoto(photo != null ? photo : "");
        return nodeRepo.save(node);
    }

    /* ── Add child node ── */
    @Transactional
    public HierarchyNode addChild(String tenantCode, Long parentId, String name, String role, String designation, String photo) {
        requireTenantAccess(tenantCode, true);
        HierarchyNode parent = nodeRepo.findById(parentId)
                .orElseThrow(() -> new RuntimeException("Parent node not found"));
        if (!tenantCode.equals(parent.getTenantCode())) {
            throw new RuntimeException("Access denied: tenant mismatch");
        }
        HierarchyNode node = new HierarchyNode();
        node.setTenantCode(tenantCode);
        node.setParentId(parentId);
        node.setName(name);
        node.setRole(role);
        node.setDesignation(designation != null ? designation : "");
        node.setPhoto(photo != null ? photo : "");
        return nodeRepo.save(node);
    }

    /* ── Update node ── */
    @Transactional
    public HierarchyNode updateNode(String tenantCode, Long nodeId, String name, String designation, String photo) {
        requireTenantAccess(tenantCode, true);
        HierarchyNode node = nodeRepo.findById(nodeId)
                .orElseThrow(() -> new RuntimeException("Node not found"));
        if (!tenantCode.equals(node.getTenantCode())) {
            throw new RuntimeException("Access denied: tenant mismatch");
        }
        if (name != null && !name.isBlank()) node.setName(name);
        if (designation != null) node.setDesignation(designation);
        if (photo != null) node.setPhoto(photo);
        return nodeRepo.save(node);
    }

    /* ── Delete node and all descendants ── */
    @Transactional
    public void deleteNode(String tenantCode, Long nodeId) {
        requireTenantAccess(tenantCode, true);
        HierarchyNode node = nodeRepo.findById(nodeId)
                .orElseThrow(() -> new RuntimeException("Node not found"));
        if (!tenantCode.equals(node.getTenantCode())) {
            throw new RuntimeException("Access denied: tenant mismatch");
        }
        if (node.getParentId() == null) {
            throw new RuntimeException("Cannot delete the root node");
        }
        deleteRecursive(tenantCode, nodeId);
    }

    private void deleteRecursive(String tenantCode, Long nodeId) {
        List<HierarchyNode> children = nodeRepo.findAllByTenantCode(tenantCode)
                .stream().filter(n -> nodeId.equals(n.getParentId())).collect(Collectors.toList());
        for (HierarchyNode child : children) {
            deleteRecursive(tenantCode, child.getId());
        }
        nodeRepo.deleteById(nodeId);
    }

    /* ── Add project ── */
    @Transactional
    public HierarchyProject addProject(String tenantCode, Long nodeId, String name, String status, String due) {
        requireTenantAccess(tenantCode, true);
        HierarchyNode node = nodeRepo.findById(nodeId)
                .orElseThrow(() -> new RuntimeException("Node not found"));
        if (!tenantCode.equals(node.getTenantCode())) {
            throw new RuntimeException("Access denied: tenant mismatch");
        }
        HierarchyProject project = new HierarchyProject();
        project.setName(name);
        project.setStatus(status != null ? status : "Planning");
        project.setDue(due != null ? due : "TBD");
        project.setNode(node);
        return projectRepo.save(project);
    }

    /* ── Delete project ── */
    @Transactional
    public void deleteProject(String tenantCode, Long projectId) {
        requireTenantAccess(tenantCode, true);
        HierarchyProject project = projectRepo.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found"));
        if (project.getNode() == null || !tenantCode.equals(project.getNode().getTenantCode())) {
            throw new RuntimeException("Access denied: tenant mismatch");
        }
        projectRepo.delete(project);
    }

    /* ── Get single node ── */
    @Transactional(readOnly = true)
    public Optional<HierarchyNode> getNode(String tenantCode, Long nodeId) {
        requireTenantAccess(tenantCode, false);
        return nodeRepo.findById(nodeId).filter(node -> tenantCode.equals(node.getTenantCode()));
    }

    @Transactional
    public User updateReportingManager(String tenantCode, Long employeeId, Long managerId) {
        requireTenantAccess(tenantCode, true);
        User employee = userRepo.findByIdAndDeletedAtIsNull(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found"));
        if (!tenantCode.equals(employee.getTenantCode()))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: tenant mismatch");
        if (managerId != null) {
            User manager = userRepo.findByIdAndDeletedAtIsNull(managerId)
                    .orElseThrow(() -> new RuntimeException("Reporting manager not found"));
            if (!tenantCode.equals(manager.getTenantCode())
                    || !java.util.Objects.equals(employee.getCompanyId(), manager.getCompanyId()))
                throw new org.springframework.security.access.AccessDeniedException("Reporting manager must belong to the same company");
            Map<Long, User> users = userRepo.findByTenantCodeAndDeletedAtIsNull(tenantCode).stream()
                    .collect(Collectors.toMap(User::getId, user -> user));
            java.util.Set<Long> visited = new java.util.HashSet<>();
            Long nextManagerId = managerId;
            while (nextManagerId != null && users.containsKey(nextManagerId)) {
                if (nextManagerId.equals(employeeId) || !visited.add(nextManagerId))
                    throw new IllegalArgumentException("Reporting relationship would create a cycle");
                User nextManager = users.get(nextManagerId);
                nextManagerId = nextManager == null ? null : nextManager.getReportingManagerId();
            }
            if (employeeId.equals(managerId))
                throw new IllegalArgumentException("Reporting relationship would create a cycle");
        }
        employee.setReportingManagerId(managerId);
        return userRepo.save(employee);
    }

    private void requireTenantAccess(String tenantCode, boolean write) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        }
        User caller = userRepo.findByEmail(authentication.getName())
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("User account not found"));
        User.Role role = caller.getRole();
        boolean platformAdmin = role == User.Role.GLOBAL_ADMIN || role == User.Role.SUPER_ADMIN;
        if (!platformAdmin && (caller.getTenantCode() == null || !caller.getTenantCode().equals(tenantCode))) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied: tenant mismatch");
        }
        if (write && !(platformAdmin || role == User.Role.COMPANY_ADMIN || role == User.Role.ADMIN)) {
            throw new org.springframework.security.access.AccessDeniedException("Read-only hierarchy access");
        }
    }
}
