package com.samayahr.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.samayahr.entity.Company;
import com.samayahr.service.CompanyService;
import com.samayahr.service.PasswordResetService;
import com.samayahr.repository.UserRepository;
import com.samayahr.entity.User;
import com.samayahr.util.JwtUtil;
import com.samayahr.service.SaasEmailCommunicationService;
import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/global-admin/companies")
@CrossOrigin(origins = "*", allowedHeaders = "*",
        methods = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT,
                   RequestMethod.DELETE, RequestMethod.PATCH, RequestMethod.OPTIONS})
public class CompanyController {
    private static final Logger log = LoggerFactory.getLogger(CompanyController.class);

    @Autowired
    private CompanyService service;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private PasswordResetService passwordResetService;

    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private SaasEmailCommunicationService communications;

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(
            @RequestBody Company company) {
        Map<String, Object> response = new HashMap<>();
        try {
            Company saved = service.createCompany(company);
            response.put("success", true);
            response.put("message", "Company created successfully");
            response.put("data", saved);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.error("Company registration failed due to a database constraint. tenantCode={}, adminEmail={}",
                    company == null ? null : company.getTenantCode(),
                    company == null ? null : company.getAdminEmail(), e);
            response.put("success", false);
            response.put("message", "Company setup could not be completed because one of the saved records conflicted with existing data.");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        } catch (IllegalArgumentException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAll() {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Companies fetched successfully");
            response.put("data", service.getAll());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> get(@PathVariable Long id) {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Company fetched successfully");
            response.put("data", service.getById(id));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }

    @GetMapping("/by-tenant/{tenantCode}")
    public ResponseEntity<Map<String, Object>> getByTenant(
            @PathVariable String tenantCode, org.springframework.security.core.Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            User actor = userRepository.findByEmail(authentication.getName()).orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Authenticated account not found"));
            if (actor.getRole() != User.Role.GLOBAL_ADMIN && !tenantCode.equals(actor.getTenantCode()))
                throw new org.springframework.security.access.AccessDeniedException("You can only view your own company branding");
            response.put("success", true);
            response.put("message", "Company fetched successfully");
            response.put("data", service.getByTenantCode(tenantCode));
            return ResponseEntity.ok(response);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(
            @PathVariable Long id, @RequestBody Company company) {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Company updated successfully");
            response.put("data", service.update(id, company));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        Map<String, Object> response = new HashMap<>();
        try {
            service.delete(id);
            response.put("success", true);
            response.put("message", "Company deleted successfully");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }

    @PatchMapping("/{id}/toggle-status")
    public ResponseEntity<Map<String, Object>> toggle(@PathVariable Long id) {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Company status toggled successfully");
            response.put("data", service.toggleStatus(id));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam String searchTerm) {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Search completed successfully");
            response.put("data", service.searchCompanies(searchTerm));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<Map<String, Object>> getByStatus(
            @PathVariable String status) {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Companies fetched successfully");
            response.put("data", service.getCompaniesByStatus(status));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> getStatistics() {
        Map<String, Object> response = new HashMap<>();
        try {
            response.put("success", true);
            response.put("message", "Statistics fetched successfully");
            response.put("data", service.getStatistics());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    @PostMapping("/company-login")
    public ResponseEntity<Map<String, Object>> companyLogin(
            @RequestBody Map<String, String> loginRequest) {
        Map<String, Object> response = new HashMap<>();
        try {
            String officialEmail = loginRequest.get("officialEmail");
            String tenantCode = loginRequest.get("tenantCode");
            if (officialEmail != null) officialEmail = officialEmail.trim();
            if (tenantCode != null) tenantCode = tenantCode.trim();

            if (officialEmail == null || officialEmail.trim().isEmpty()) {
                response.put("success", false);
                response.put("message", "Official email is required");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(response);
            }
            if (tenantCode == null || tenantCode.trim().isEmpty()) {
                response.put("success", false);
                response.put("message", "Tenant code is required");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(response);
            }

            Optional<Company> companyOpt =
                    service.findByOfficialEmailAndTenantCode(
                            officialEmail, tenantCode);
            if (!companyOpt.isPresent()) {
                response.put("success", false);
                response.put("message",
                        "Invalid credentials. Please check your official "
                        + "email and tenant code.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(response);
            }

            Company company = companyOpt.get();
            if (!"active".equalsIgnoreCase(company.getStatus())) {
                response.put("success", false);
                response.put("message",
                        "Company account is not active. Please contact support.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(response);
            }

            String accountEmail = company.getAdminEmail() == null || company.getAdminEmail().isBlank()
                    ? officialEmail : company.getAdminEmail().trim().toLowerCase();
            User portalUser = userRepository.findByEmailAndTenantCode(accountEmail, company.getTenantCode())
                    .filter(u -> u.getRole() == User.Role.COMPANY_ADMIN || u.getRole() == User.Role.ADMIN)
                    .filter(u -> u.getCompanyId() == null || u.getCompanyId().equals(company.getId()))
                    .orElse(null);
            if (portalUser == null) {
                if (userRepository.findByEmail(accountEmail).isPresent()) {
                    response.put("success", false);
                    response.put("message", "The company admin email is already assigned to another account. Contact your administrator.");
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
                }
                portalUser = new User();
                portalUser.setFullName(company.getAdmin() == null || company.getAdmin().isBlank()
                        ? company.getDisplayName() : company.getAdmin().trim());
                portalUser.setEmail(accountEmail);
                portalUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
                portalUser.setRole(User.Role.COMPANY_ADMIN);
                portalUser.setStatus(User.Status.ACTIVE);
                portalUser.setIsAdmin(true);
                portalUser.setIsActive(true);
                portalUser.setApproved(true);
                portalUser.setTenantCode(company.getTenantCode());
                portalUser.setCompanyId(company.getId());
                portalUser.setCompanyName(company.getDisplayName());
                portalUser.setOnboardingStatus(User.OnboardingStatus.NOT_STARTED);
                portalUser.setOnboardingStep(0);
                portalUser = userRepository.save(portalUser);
            }
            if (portalUser.getDeletedAt() != null || portalUser.getStatus() != User.Status.ACTIVE) {
                response.put("success", false);
                response.put("message", "The company admin account is inactive. Contact your administrator.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }
            if (portalUser.getRole() == User.Role.ADMIN) {
                portalUser.setRole(User.Role.COMPANY_ADMIN);
                portalUser = userRepository.save(portalUser);
            }            if (portalUser.getCompanyId() == null || portalUser.getCompanyName() == null) {
                if (portalUser.getCompanyId() == null) portalUser.setCompanyId(company.getId());
                if (portalUser.getCompanyName() == null) portalUser.setCompanyName(company.getDisplayName());
                portalUser = userRepository.save(portalUser);
            }
            List<User> tenantUsers = userRepository.findByTenantCodeAndDeletedAtIsNull(company.getTenantCode());
            for (User tenantUser : tenantUsers) {
                if (tenantUser.getCompanyId() == null) {
                    tenantUser.setCompanyId(company.getId());
                    if (tenantUser.getCompanyName() == null) tenantUser.setCompanyName(company.getDisplayName());
                }
            }
            userRepository.saveAll(tenantUsers);
            var principal = new org.springframework.security.core.userdetails.User(
                    portalUser.getEmail(), portalUser.getPassword(),
                    java.util.List.of(new SimpleGrantedAuthority(portalUser.getRole().name())));
            String accessToken = jwtUtil.generateToken(principal);

            Map<String, Object> companyData = new HashMap<>();
            companyData.put("token", accessToken);
            companyData.put("userId", portalUser.getId());
            companyData.put("fullName", portalUser.getFullName());
            companyData.put("userEmail", portalUser.getEmail());
            companyData.put("companyId", company.getId());
            companyData.put("displayName",   company.getDisplayName());
            companyData.put("legalName",     company.getLegalName());
            companyData.put("adminEmail",    company.getAdminEmail());
            companyData.put("officialEmail", company.getOfficialEmail());
            companyData.put("tenantCode",    company.getTenantCode());
            companyData.put("role",          company.getRole());
            companyData.put("status",        company.getStatus());
            // ✅ Include logo URL so frontend can display it immediately
            companyData.put("logoUrl",       company.getLogoUrl());

            response.put("success", true);
            response.put("message", "Company login successful");
            response.put("data", companyData);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "Login failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    // ── Send Credentials ─────────────────────────────────────────────────────

    /**
     * POST /api/global-admin/companies/{id}/send-credentials
     * Sends login credentials (tenant code, admin email, login URL) to the company admin.
     */
    @PostMapping("/{id}/send-credentials")
    public ResponseEntity<Map<String, Object>> sendCredentials(@PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean resend) {
        Map<String, Object> response = new HashMap<>();
        try {
            Company company = service.getById(id);
            String toEmail = company.getAdminEmail() == null ? null : company.getAdminEmail().trim().toLowerCase();
            if (toEmail == null || toEmail.isEmpty()) {
                response.put("success", false);
                response.put("message", "No email address found for this company");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
            if ("SUBMITTED".equals(company.getInvitationEmailStatus()) && company.getInvitationSentAt() != null
                    && company.getInvitationSentAt().isAfter(LocalDateTime.now().minusMinutes(5)) && !resend) {
                response.put("success", false);
                response.put("message", "An invitation was just submitted. Wait five minutes or choose explicit resend.");
                return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
            }
            User admin = userRepository.findByEmailAndTenantCode(toEmail, company.getTenantCode())
                    .filter(user -> user.getRole() == User.Role.SUPER_ADMIN
                            || user.getRole() == User.Role.COMPANY_ADMIN
                            || user.getRole() == User.Role.ADMIN)
                    .orElse(null);
            boolean sent = false;
            if (admin != null && passwordResetService != null && company.getTenantCode() != null) {
                String setupLink = passwordResetService.createAccountSetupLink(admin);
                String body = "<p>Hello " + communications.escape(admin.getFullName()) + ",</p><p>Your company workspace for <b>" + communications.escape(company.getDisplayName()) + "</b> is ready.</p><p><b>Company:</b> " + communications.escape(company.getDisplayName()) + "<br><b>Tenant Code:</b> " + communications.escape(company.getTenantCode()) + "<br><b>Login Email:</b> " + communications.escape(admin.getEmail()) + "<br><b>Login URL:</b> <a href=\"" + communications.loginUrl() + "\">" + communications.loginUrl() + "</a></p><p><a href=\"" + setupLink + "\">Securely set up your password</a>. This link expires in one hour and can only be used once.</p>";
                sent = communications.sendOnce("COMPANY_INVITATION", "COMPANY_INVITATION:" + company.getId() + ":" + UUID.randomUUID(), company, admin.getId(), admin.getEmail(),
                        "Your SamayaHR Company Account Is Ready — Official Access Invitation", "GLOBAL_ADMIN_INVITATION", body);
            }
            company.setInvitationEmailStatus(sent ? "SUBMITTED" : "FAILED");
            company.setOnboardingStatus(sent ? "INVITATION_SENT" : "INVITATION_DELIVERY_FAILED");
            if (sent) company.setInvitationSentAt(LocalDateTime.now());
            service.update(id, company);
            response.put("success", sent);
            response.put("emailSent", sent);
            response.put("message", sent
                    ? "Official account invitation submitted to " + toEmail
                    : "No matching Super Admin account was found or the invitation could not be submitted.");
            return ResponseEntity.status(sent ? HttpStatus.OK : HttpStatus.BAD_REQUEST).body(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    // ── Logo upload endpoints ─────────────────────────────────────────────────

    /**
     * POST /api/global-admin/companies/{id}/upload-logo
     * Uploads company logo to Cloudinary.
     * Stored under: hrms/{tenantCode}/company_logo/
     * Sets Company.logoUrl — used directly by salary slip PDF generator.
     */
    @PostMapping(value = "/{id}/upload-logo",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadLogo(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        Map<String, Object> response = new HashMap<>();
        try {
            Company company = service.uploadLogo(id, file);
            response.put("success",  true);
            response.put("message",  "Logo uploaded successfully");
            response.put("logoUrl",  company.getLogoUrl());
            response.put("data",     company);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    /**
     * DELETE /api/global-admin/companies/{id}/logo
     * Removes logo from Cloudinary and clears logoUrl in DB.
     */
    @DeleteMapping("/{id}/logo")
    public ResponseEntity<Map<String, Object>> deleteLogo(@PathVariable Long id) {
        Map<String, Object> response = new HashMap<>();
        try {
            service.deleteLogo(id);
            response.put("success", true);
            response.put("message", "Logo deleted successfully");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }
}
