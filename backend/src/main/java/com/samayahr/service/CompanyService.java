package com.samayahr.service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.dao.DuplicateKeyException;

import com.samayahr.entity.Company;
import com.samayahr.repository.CompanyRepository;

@Service
@Transactional
public class CompanyService {

    @Autowired private CompanyRepository        repo;
    @Autowired private ActivityLogService       activityLogService;
    @Autowired private Salaryslipsettingsservice salarySlipSettingsService;
    @Autowired private CloudinaryService        cloudinaryService;
    @Autowired private StorageCoordinator       storageCoordinator;
    @Autowired private SaasEmailCommunicationService communications;
    @Autowired private RedisEntitlementCache entitlementCache;
    @Autowired private UserService userService;

    // ── Create ────────────────────────────────────────────────────────────────

    public Company createCompany(Company company) {
        if (company == null) throw new IllegalArgumentException("Company details are required");

        company.setLegalName(trimToNull(company.getLegalName()));
        company.setDisplayName(trimToNull(company.getDisplayName()));
        company.setTenantCode(normalizeTenantCode(company.getTenantCode()));
        company.setAdmin(trimToNull(company.getAdmin()));
        company.setAdminEmail(normalizeEmail(company.getAdminEmail()));

        requireValue(company.getLegalName(), "Legal company name is required");
        requireValue(company.getDisplayName(), "Display company name is required");
        requireValue(company.getTenantCode(), "Tenant code is required");
        requireValue(company.getAdmin(), "Company admin name is required");
        requireValue(company.getAdminEmail(), "Company admin email is required");
        if (!company.getAdminEmail().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))
            throw new IllegalArgumentException("Enter a valid company admin email address");

        // File references are set only by the authenticated Cloudinary upload flow.
        company.setLogoUrl(null);
        company.setLogoPublicId(null);
        if (repo.existsByDisplayNameIgnoreCase(company.getDisplayName()))
            throw new DuplicateKeyException("Company with display name '"
                    + company.getDisplayName() + "' already exists");

        if (repo.existsByAdminEmailIgnoreCase(company.getAdminEmail()))
            throw new DuplicateKeyException("Admin email '"
                    + company.getAdminEmail() + "' already exists");

        if (userService.isEmailRegistered(company.getAdminEmail()))
            throw new DuplicateKeyException("Admin email '" + company.getAdminEmail()
                    + "' already belongs to an existing user account. Use a different admin email.");

        if (repo.existsByTenantCodeIgnoreCase(company.getTenantCode()))
            throw new DuplicateKeyException("Tenant code '"
                    + company.getTenantCode() + "' already exists");

        if (company.getCreatedDate() == null)  company.setCreatedDate(LocalDate.now());
        if (company.getUpdatedDate() == null)  company.setUpdatedDate(LocalDate.now());
        if (company.getEmployees() == null)    company.setEmployees(0);
        if (company.getStorage() == null)      company.setStorage("0 GB");
        if (company.getStatus() == null)       company.setStatus("active");
        if (company.getSubscriptionStatus() == null) company.setSubscriptionStatus("ACTIVE");
        if (company.getRole() == null)         company.setRole("COMPANY_ADMIN");
        if (company.getPlan() == null)         company.setPlan("Basic");
        if (company.getEmployeeLimit() == null) company.setEmployeeLimit(50);
        if (company.getStorageLimit() == null)  company.setStorageLimit("10 GB");
        if (company.getBillingCycle() == null)  company.setBillingCycle("monthly");

        Company saved = repo.save(company);

        Map<String, String> adminPayload = new HashMap<>();
        adminPayload.put("name", saved.getAdmin());
        adminPayload.put("email", saved.getAdminEmail());
        adminPayload.put("role", "COMPANY_ADMIN");
        if (saved.getMobileNumber() != null) adminPayload.put("mobile", saved.getMobileNumber());
        Map<String, Object> adminSetup = userService.createAdminForTenantCompany(
                saved.getTenantCode(), saved.getId(), adminPayload);
        boolean adminSetupEmailSent = Boolean.TRUE.equals(adminSetup.get("emailSent"));

        String welcomeName = communications.escape(saved.getAdmin() == null ? "there" : saved.getAdmin());
        String welcomeCompany = communications.escape(saved.getDisplayName());
        boolean welcomeSent = communications.sendOnce("COMPANY_WELCOME", "COMPANY_WELCOME:" + saved.getId(), saved, saved.getId(), saved.getAdminEmail(),
                "Welcome to SamayaHR — Your Company Registration Is Confirmed", "COMPANY_CREATED",
                "<p>Hello " + welcomeName + ",</p><p>Welcome to SamayaHR. We are pleased to confirm that <b>" + welcomeCompany + "</b> has been registered.</p><p>Your account onboarding and access setup will be handled by our team. You will receive a separate official invitation when workspace access is ready.</p>");
        saved.setWelcomeEmailStatus(welcomeSent ? "SUBMITTED" : "FAILED");
        saved.setOnboardingStatus(adminSetupEmailSent
                ? "AWAITING_ADMIN_PASSWORD_SETUP" : "ADMIN_CREATED_SETUP_EMAIL_FAILED");
        saved = repo.save(saved);

        try {
            salarySlipSettingsService.createDefaults(saved.getTenantCode());
        } catch (Exception e) {
            System.out.println("Could not create default salary slip settings: "
                    + e.getMessage());
        }

        safeLog("COMPANY_CREATED",
                "New company " + safe(saved.getDisplayName()) + " registered",
                "success", "Company", saved.getId(),
                saved.getTenantCode(), null, saved.getAdmin());

        return saved;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeEmail(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toLowerCase(java.util.Locale.ROOT);
    }

    private static String normalizeTenantCode(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.replaceAll("\\s+", "").toUpperCase(java.util.Locale.ROOT);
    }

    private static void requireValue(String value, String message) {
        if (value == null) throw new IllegalArgumentException(message);
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    public List<Company> getAll() { return repo.findAll(); }

    public Company getById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Company not found with ID: " + id));
    }

    public Company getByTenantCode(String tenantCode) {
        return repo.findByTenantCode(tenantCode)
                .orElseThrow(() -> new RuntimeException(
                        "Company not found for tenant: " + tenantCode));
    }

    // ── Update ────────────────────────────────────────────────────────────────

    public Company update(Long id, Company data) {
        Company c = getById(id);
        String previousTenantCode = c.getTenantCode();

        if (data.getDisplayName() != null
                && !c.getDisplayName().equals(data.getDisplayName())
                && repo.existsByDisplayName(data.getDisplayName()))
            throw new RuntimeException("Company with display name '"
                    + data.getDisplayName() + "' already exists");

        if (data.getAdminEmail() != null
                && !c.getAdminEmail().equals(data.getAdminEmail())
                && repo.existsByAdminEmail(data.getAdminEmail()))
            throw new RuntimeException("Admin email '"
                    + data.getAdminEmail() + "' already exists");

        if (data.getTenantCode() != null
                && !c.getTenantCode().equals(data.getTenantCode())
                && repo.existsByTenantCode(data.getTenantCode()))
            throw new RuntimeException("Tenant code '"
                    + data.getTenantCode() + "' already exists");

        if (data.getLegalName() != null)        c.setLegalName(data.getLegalName());
        if (data.getDisplayName() != null)      c.setDisplayName(data.getDisplayName());
        if (data.getTenantCode() != null)       c.setTenantCode(data.getTenantCode());
        if (data.getOrganizationType() != null) c.setOrganizationType(data.getOrganizationType());
        if (data.getIndustry() != null)         c.setIndustry(data.getIndustry());
        if (data.getAdmin() != null)            c.setAdmin(data.getAdmin());
        if (data.getAdminEmail() != null)       c.setAdminEmail(data.getAdminEmail());
        if (data.getMobileNumber() != null)     c.setMobileNumber(data.getMobileNumber());
        if (data.getRole() != null)             c.setRole(data.getRole());
        if (data.getAddress() != null)          c.setAddress(data.getAddress());
        if (data.getCity() != null)             c.setCity(data.getCity());
        if (data.getState() != null)            c.setState(data.getState());
        if (data.getCountry() != null)          c.setCountry(data.getCountry());
        if (data.getPincode() != null)          c.setPincode(data.getPincode());
        if (data.getOfficialEmail() != null)    c.setOfficialEmail(data.getOfficialEmail());
        if (data.getPhoneNumber() != null)      c.setPhoneNumber(data.getPhoneNumber());
        if (data.getWebsite() != null)          c.setWebsite(data.getWebsite());
        if (data.getPlan() != null)             c.setPlan(data.getPlan());
        if (data.getEmployeeLimit() != null)    c.setEmployeeLimit(data.getEmployeeLimit());
        if (data.getStorageLimit() != null)     c.setStorageLimit(data.getStorageLimit());
        if (data.getBillingCycle() != null)     c.setBillingCycle(data.getBillingCycle());
        if (data.getStartDate() != null)        c.setStartDate(data.getStartDate());
        if (data.getExpiryDate() != null) {
            if (c.getExpiryDate() != null && !c.getExpiryDate().equals(data.getExpiryDate())) {
                c.setSubscriptionStatus("ACTIVE");
                c.setRenewalStatus("RENEWED");
            }
            c.setExpiryDate(data.getExpiryDate());
        }
        if (data.getOnboardingStatus() != null) c.setOnboardingStatus(data.getOnboardingStatus());
        if (data.getWelcomeEmailStatus() != null) c.setWelcomeEmailStatus(data.getWelcomeEmailStatus());
        if (data.getInvitationEmailStatus() != null) c.setInvitationEmailStatus(data.getInvitationEmailStatus());
        if (data.getInvitationSentAt() != null) c.setInvitationSentAt(data.getInvitationSentAt());
        if (data.getSubscriptionStatus() != null) c.setSubscriptionStatus(data.getSubscriptionStatus());
        if (data.getRenewalStatus() != null) c.setRenewalStatus(data.getRenewalStatus());
        if (data.getStatus() != null)           c.setStatus(data.getStatus());

        c.setUpdatedDate(LocalDate.now());
        Company updated = repo.save(c);
        entitlementCache.evictTenantAfterCommit(previousTenantCode);
        if (!java.util.Objects.equals(previousTenantCode, updated.getTenantCode())) {
            entitlementCache.evictTenantAfterCommit(updated.getTenantCode());
        }

        safeLog("COMPANY_UPDATED",
                "Company " + safe(updated.getDisplayName()) + " updated",
                "info", "Company", updated.getId(),
                updated.getTenantCode(), null, updated.getAdmin());

        return updated;
    }

    // ── Logo upload — Cloudinary ──────────────────────────────────────────────

    /**
     * Upload company logo to Cloudinary.
     * Stored under: hrms/{tenantCode}/company_logo/
     * Sets Company.logoUrl and Company.logoPublicId.
     * Used by salary slip PDF to display the company logo.
     */
    @Transactional
    public Company uploadLogo(Long companyId, MultipartFile file)
            throws IOException {

        Company company = getById(companyId);

        if (file == null || file.isEmpty())
            throw new RuntimeException("Please select an image file");
        if (file.getSize() > 2 * 1024 * 1024)
            throw new RuntimeException("Logo must be less than 2MB");

        String ct = file.getContentType();
        if (ct == null
                || (!ct.equals("image/jpeg") && !ct.equals("image/jpg")
                        && !ct.equals("image/png")
                        && !ct.equals("image/svg+xml")))
            throw new RuntimeException(
                    "Only JPEG, PNG, and SVG files are allowed");

        String oldPublicId = company.getLogoPublicId();
        StorageCoordinator.UploadedAsset result = storageCoordinator.uploadCompanyFile(
                company.getId(), StoragePathResolver.Category.COMPANY_LOGO, file,
                2L * 1024 * 1024, StorageCoordinator.Access.PUBLIC);

        company.setLogoUrl(result.secureUrl());
        company.setLogoPublicId(result.publicId());
        company.setUpdatedDate(LocalDate.now());

        Company saved = repo.save(company);

        if (oldPublicId != null && !oldPublicId.equals(result.publicId())) {
            storageCoordinator.deleteAfterCommit(oldPublicId, "image");
        }

        safeLog("COMPANY_LOGO_UPLOADED",
                "Logo uploaded for " + safe(saved.getDisplayName()),
                "success", "Company", saved.getId(),
                saved.getTenantCode(), null, saved.getAdmin());

        return saved;
    }

    /**
     * Delete company logo from Cloudinary and clear the URL.
     */
    @Transactional
    public Company deleteLogo(Long companyId) {
        Company company = getById(companyId);
        if (company.getLogoPublicId() != null) {
            String oldPublicId = company.getLogoPublicId();
            company.setLogoUrl(null);
            company.setLogoPublicId(null);
            company.setUpdatedDate(LocalDate.now());
            repo.save(company);
            storageCoordinator.deleteAfterCommit(oldPublicId, "image");
        }
        return company;
    }

    // ── Delete / Toggle ───────────────────────────────────────────────────────

    public void delete(Long id) {
        Company c = getById(id);
        repo.deleteById(id);
        entitlementCache.evictTenantAfterCommit(c.getTenantCode());
        safeLog("COMPANY_DELETED",
                "Company " + safe(c.getDisplayName()) + " deleted",
                "danger", "Company", c.getId(),
                c.getTenantCode(), null, c.getAdmin());
    }

    public Company toggleStatus(Long id) {
        Company c = getById(id);
        c.setStatus("active".equalsIgnoreCase(c.getStatus())
                ? "suspended" : "active");
        c.setUpdatedDate(LocalDate.now());
        Company saved = repo.save(c);
        entitlementCache.evictTenantAfterCommit(saved.getTenantCode());
        safeLog("COMPANY_STATUS_CHANGED",
                "Company " + safe(saved.getDisplayName())
                        + " status changed to " + safe(saved.getStatus()),
                "warning", "Company", saved.getId(),
                saved.getTenantCode(), null, saved.getAdmin());
        return saved;
    }

    // ── Search / Filter ───────────────────────────────────────────────────────

    public List<Company> searchCompanies(String searchTerm) {
        return repo.searchCompanies(searchTerm);
    }

    public List<Company> getCompaniesByStatus(String status) {
        return repo.findByStatus(status);
    }

    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalCompanies",     repo.count());
        stats.put("activeCompanies",    repo.countByStatus("active"));
        stats.put("suspendedCompanies", repo.countByStatus("suspended"));
        Long emp = repo.getTotalEmployees();
        stats.put("totalEmployees", emp != null ? emp : 0);
        return stats;
    }

    public Optional<Company> findByOfficialEmailAndTenantCode(
            String officialEmail, String tenantCode) {
        Optional<Company> companyOpt =
                repo.findByOfficialEmailAndTenantCode(officialEmail, tenantCode);
        if (companyOpt.isPresent()) {
            Company c = companyOpt.get();
            safeLog("COMPANY_LOGIN",
                    "Company login: " + safe(c.getDisplayName()),
                    "info", "Auth", c.getId(),
                    c.getTenantCode(), null, c.getAdmin());
        }
        return companyOpt;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void safeLog(String eventType, String message, String severity,
                          String tag, Long companyId, String tenantCode,
                          Long actorUserId, String actorName) {
        try {
            activityLogService.log(eventType, message, severity, tag,
                    companyId, tenantCode, actorUserId, actorName);
        } catch (Exception e) {
            System.out.println("ActivityLog failed: " + e.getMessage());
        }
    }

    private String safe(String v) {
        return (v == null || v.trim().isEmpty()) ? "-" : v.trim();
    }
}
