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
    private StorageCoordinator storageCoordinator;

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

        // A requested upload must fail visibly when storage is unavailable.
        if (file != null && !file.isEmpty() && !cloudinaryService.isConfigured()) {
            throw new IllegalStateException("Cloudinary storage is not configured; the policy file was not uploaded.");
        }

        // Upload file to Cloudinary if provided
        if (file != null && !file.isEmpty()) {
            try {
                StorageCoordinator.UploadedAsset result = storageCoordinator.uploadCompanyFile(
                        actor.getCompanyId(), StoragePathResolver.Category.HR_POLICY,
                        file, 20L * 1024 * 1024, StorageCoordinator.Access.PRIVATE);
                policy.setFileUrl(result.secureUrl());
                policy.setFilePublicId(result.publicId());
                policy.setFileResourceType(result.resourceType());
                policy.setFileAccessType("authenticated");
                policy.setFileName(result.originalFilename());
                policy.setFileType(result.mimeType());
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

    public PolicyFile downloadPolicyFile(Long id) throws IOException {
        Policy policy = getPolicyById(id)
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Policy is unavailable in your company"));
        if (!policy.isFileAvailable()) throw new IllegalArgumentException("This policy has no attached file.");
        String url = policy.getFileUrl();
        if (policy.getFilePublicId() != null && !policy.getFilePublicId().isBlank()) {
            String resourceType = policy.getFileResourceType() == null ? "raw" : policy.getFileResourceType();
            String accessType = policy.getFileAccessType() == null ? "upload" : policy.getFileAccessType();
            String format = "image".equals(resourceType) ? fileExtension(policy.getFileName()) : null;
            url = cloudinaryService.signedDeliveryUrl(policy.getFilePublicId(), resourceType, accessType, format);
        }
        byte[] bytes = cloudinaryService.downloadDeliveryUrl(url, 20L * 1024 * 1024);
        return new PolicyFile(bytes, policy.getFileName(), policy.getFileType());
    }

    private String fileExtension(String name) {
        if (name == null) return null;
        int dot = name.lastIndexOf('.');
        return dot >= 0 && dot < name.length() - 1 ? name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT) : null;
    }

    public record PolicyFile(byte[] bytes, String fileName, String fileType) {}

    /* ── Soft-delete a policy ── */
    @org.springframework.transaction.annotation.Transactional
    public void deletePolicy(Long id) {
        Policy policy = policyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found"));
        if (!isAccessiblePolicy(policy))
            throw new org.springframework.security.access.AccessDeniedException("Policy is outside your company");
        requireTenantManager();
        policy.setIsActive(false);
        policyRepository.save(policy);
        if (policy.getFilePublicId() != null && !policy.getFilePublicId().isBlank())
            storageCoordinator.deleteAfterCommit(policy.getFilePublicId(), policy.getFileResourceType(), policy.getFileAccessType());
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
