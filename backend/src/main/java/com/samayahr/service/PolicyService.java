package com.samayahr.service;

import com.samayahr.entity.Policy;
import com.samayahr.entity.User;
import com.samayahr.repository.PolicyRepository;
import com.samayahr.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class PolicyService {

    @Autowired
    private PolicyRepository policyRepository;

    @Autowired
    private CloudinaryService cloudinaryService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    /* ── Get all active policies for a tenant ── */
    public List<Policy> getPoliciesByTenant(String tenantCode) {
        validateTenantRead(tenantCode);
        return policyRepository.findByTenantCodeAndIsActiveTrueOrderByCreatedAtDesc(tenantCode);
    }

    /* ── Get all policies for a tenant (including inactive) ── */
    public List<Policy> getAllPoliciesByTenant(String tenantCode) {
        validateTenantRead(tenantCode);
        return policyRepository.findByTenantCodeOrderByCreatedAtDesc(tenantCode);
    }

    /* ── Get active policies for a tenant filtered by type ── */
    public List<Policy> getPoliciesByTenantAndType(String tenantCode, String policyType) {
        validateTenantRead(tenantCode);
        return policyRepository.findByTenantCodeAndPolicyTypeAndIsActiveTrueOrderByCreatedAtDesc(tenantCode, policyType);
    }

    /* ── Create a new policy ── */
    public Policy createPolicy(
            String title,
            String description,
            String tenantCode,
            Long companyId,
            Long createdBy,
            String policyType,
            MultipartFile file) throws IOException {

        User actor = requireTenantManager();
        if (!java.util.Objects.equals(actor.getTenantCode(), tenantCode))
            throw new org.springframework.security.access.AccessDeniedException("Policy tenant is outside your company");
        Policy policy = new Policy();
        policy.setTitle(title);
        policy.setDescription(description);
        policy.setTenantCode(actor.getTenantCode());
        policy.setCompanyId(actor.getCompanyId());
        policy.setCreatedBy(actor.getId());
        policy.setPolicyType(policyType != null && !policyType.isBlank() ? policyType : "COMPANY_POLICY");
        policy.setIsActive(true);

        // Resolve creator name
        policy.setCreatedByName(actor.getFullName());

        // Upload file to Cloudinary if provided
        if (file != null && !file.isEmpty() && cloudinaryService.isConfigured()) {
            String contentType = file.getContentType();
            boolean isImage = contentType != null && contentType.startsWith("image/");
            String resourceType = isImage ? "image" : "raw";
            String originalName = file.getOriginalFilename();
            String extension = originalName != null && originalName.lastIndexOf('.') >= 0
                    ? originalName.substring(originalName.lastIndexOf('.')).replaceAll("[^a-zA-Z0-9.]", "")
                    : "";
            Map<String, Object> options = new java.util.HashMap<>();
            options.put("folder", "hrms/" + actor.getTenantCode() + "/policies");
            options.put("resource_type", resourceType);
            options.put("public_id", "policy_" + System.currentTimeMillis()
                    + ("raw".equals(resourceType) ? extension : ""));
            options.put("overwrite", false);
            try {
                Map<String, Object> result = cloudinaryService.uploadRawBytes(file.getBytes(), options);
                policy.setFileUrl(cloudinaryService.getSecureUrl(result));
                policy.setFileName(originalName);
                policy.setFileType(contentType);
            } catch (IOException e) {
                throw new IOException("Failed to upload policy file: " + e.getMessage(), e);
            }
        }

        return policyRepository.save(policy);
    }

    /* ── Get policy by ID ── */
    public Optional<Policy> getPolicyById(Long id) {
        return policyRepository.findById(id).filter(this::isAccessiblePolicy);
    }

    /* ── Soft-delete a policy ── */
    public void deletePolicy(Long id) {
        Policy policy = policyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found"));
        if (!isAccessiblePolicy(policy))
            throw new org.springframework.security.access.AccessDeniedException("Policy is outside your company");
        requireTenantManager();
        policy.setIsActive(false);
        policyRepository.save(policy);
    }

    /* ── Hard-delete a policy ── */
    public void hardDeletePolicy(Long id) {
        Policy policy = policyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found"));
        if (!isAccessiblePolicy(policy))
            throw new org.springframework.security.access.AccessDeniedException("Policy is outside your company");
        requireTenantManager();
        policyRepository.delete(policy);
    }

    /* ── Count active policies for a tenant ── */
    public long countByTenant(String tenantCode) {
        validateTenantRead(tenantCode);
        return policyRepository.countByTenantCodeAndIsActiveTrue(tenantCode);
    }

    private void validateTenantRead(String tenantCode) {
        User actor = userService.getCurrentUser();
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return;
        if (tenantCode == null || !java.util.Objects.equals(actor.getTenantCode(), tenantCode))
            throw new org.springframework.security.access.AccessDeniedException("Requested policy tenant is outside your company");
        if (actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.EMPLOYEE)
            throw new org.springframework.security.access.AccessDeniedException("Company access is required");
    }

    private boolean isAccessiblePolicy(Policy policy) {
        User actor = userService.getCurrentUser();
        if (actor.getRole() == User.Role.GLOBAL_ADMIN) return true;
        return java.util.Objects.equals(actor.getTenantCode(), policy.getTenantCode())
                && (policy.getCompanyId() == null || java.util.Objects.equals(actor.getCompanyId(), policy.getCompanyId()));
    }

    private User requireTenantManager() {
        User actor = userService.getCurrentUser();
        if (actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN
                && actor.getRole() != User.Role.SUPER_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Company HR administration access is required");
        if (actor.getTenantCode() == null || actor.getCompanyId() == null)
            throw new org.springframework.security.access.AccessDeniedException("Company tenant context is missing");
        return actor;
    }
}
