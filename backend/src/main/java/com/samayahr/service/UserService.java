package com.samayahr.service;

import java.time.LocalDateTime;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.samayahr.entity.User;
import com.samayahr.repository.UserRepository;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CloudinaryService cloudinaryService;

    @Autowired
    private StorageCoordinator storageCoordinator;

    @Value("${file.upload-dir:./uploads}")
    private String uploadDirectory;

    // ✅ NEW — delegates changePassword to enforce monthly limit
    @Autowired(required = false)
    private EmployeeLoginAccessService employeeLoginAccessService;

    @Autowired(required = false)
    private PasswordResetService passwordResetService;

    // ========== TENANT-AWARE METHODS ==========

    public List<User> getAllUsersByTenant(String tenantCode) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        requireTenantAccess(tenantCode, false);
        return scopeByCompany(userRepository.findByTenantCodeAndDeletedAtIsNull(tenantCode), tenantCode);
    }

    public List<User> getEmployeesByTenant(String tenantCode) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        requireTenantAccess(tenantCode, false);
        return scopeByCompany(userRepository.findEmployeesByTenantCode(tenantCode), tenantCode);
    }

    public long getEmployeeCountByTenant(String tenantCode) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        requireTenantAccess(tenantCode, false);
        return getEmployeesByTenant(tenantCode).size();
    }

    public List<User> searchUsersByTenant(String tenantCode, String query) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        requireTenantAccess(tenantCode, false);
        if (query == null || query.trim().isEmpty()) return List.of();
        return scopeByCompany(userRepository.searchUsersByTenantCode(tenantCode, query), tenantCode);
    }

    public List<User> getUsersByTenantAndDepartment(String tenantCode,
                                                      String department) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        requireTenantAccess(tenantCode, false);
        return scopeByCompany(userRepository.findByTenantCodeAndDepartment(tenantCode, department), tenantCode);
    }

    public List<User> getUsersByTenantAndStatus(String tenantCode,
                                                  String statusStr) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        requireTenantAccess(tenantCode, false);
        return scopeByCompany(userRepository.findByTenantCodeAndStatus(tenantCode,
                User.Status.valueOf(statusStr.toUpperCase())), tenantCode);
    }

    public User getUserByIdWithTenantValidation(Long id, String tenantCode) {
        requireTenantAccess(tenantCode, false);
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "User not found with id: " + id));
        if (!user.getTenantCode().equals(tenantCode))
            throw new RuntimeException(
                    "Access denied: User does not belong to your company");
        User caller = getAuthenticatedUser();
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && !java.util.Objects.equals(caller.getCompanyId(), user.getCompanyId()))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");
        return user;
    }

    @Transactional
    public User updateUserWithTenantValidation(Long id, User userDetails,
                                                String tenantCode) {
        requireTenantAccess(tenantCode, true);
        User user = getUserByIdWithTenantValidation(id, tenantCode);
        if (userDetails.getFullName() != null)
            user.setFullName(userDetails.getFullName());
        if (userDetails.getEmail() != null) {
            String normalizedEmail = userDetails.getEmail().trim().toLowerCase();
            if (userRepository.existsByEmail(normalizedEmail)
                    && !normalizedEmail.equalsIgnoreCase(user.getEmail()))
                throw new RuntimeException(
                        "Email is already registered");
            user.setEmail(normalizedEmail);
        }
        if (userDetails.getMobile() != null)
            user.setMobile(userDetails.getMobile());
        if (userDetails.getPosition() != null)
            user.setPosition(userDetails.getPosition());
        if (userDetails.getDepartment() != null)
            user.setDepartment(userDetails.getDepartment());
        if (userDetails.getStatus() != null)
            user.setStatus(userDetails.getStatus());
        if (userDetails.getEmployeeId() != null) {
            String employeeId = userDetails.getEmployeeId().trim();
            if (userRepository.existsByEmployeeIdAndTenantCode(employeeId, tenantCode)
                    && !java.util.Objects.equals(user.getEmployeeId(), employeeId))
                throw new RuntimeException(
                        "Employee ID already exists for another employee in this company");
            user.setEmployeeId(employeeId);
        }
        user.setUpdatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    @Transactional
    public void deleteUserWithTenantValidation(Long id, String tenantCode) {
        requireTenantAccess(tenantCode, true);
        userRepository.delete(getUserByIdWithTenantValidation(id, tenantCode));
    }

    // ========== EXISTING METHODS ==========

    public List<User> getAllUsers() {
        User caller = getAuthenticatedUser();
        if (caller.getRole() == User.Role.GLOBAL_ADMIN || caller.getRole() == User.Role.SUPER_ADMIN)
            return userRepository.findAll();
        return userRepository.findByTenantCodeAndDeletedAtIsNull(caller.getTenantCode()).stream()
                .filter(user -> java.util.Objects.equals(caller.getCompanyId(), user.getCompanyId())).toList();
    }

    public List<User> getGlobalAdminUserDirectory() {
        User caller = getAuthenticatedUser();
        if (caller.getRole() != User.Role.GLOBAL_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Global Admin access required");
        // Include inactive accounts so Global Admin can inspect and reactivate them.
        return userRepository.findAll();
    }

    public List<User> getEmployeesForGlobalAdminCompany(String tenantCode, Long companyId) {
        User caller = getAuthenticatedUser();
        if (caller.getRole() != User.Role.GLOBAL_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Global Admin access required");
        if (tenantCode == null || tenantCode.isBlank() || companyId == null)
            throw new IllegalArgumentException("Company tenant context is required");
        return userRepository.findEmployeesByTenantCompany(tenantCode.trim(), companyId);
    }

    public User getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "User not found with id: " + id));
        User caller = getAuthenticatedUser();
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && (!java.util.Objects.equals(caller.getTenantCode(), user.getTenantCode())
                || !java.util.Objects.equals(caller.getCompanyId(), user.getCompanyId())))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");
        return user;
    }

    public User getCurrentUser() {
        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || auth.getPrincipal().equals("anonymousUser"))
            throw new RuntimeException("User is not authenticated");
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Transactional
    public User updateUser(Long id, User userDetails) {
        User user = getUserById(id);
        User caller = getAuthenticatedUser();
        boolean platformAdmin = caller.getRole() == User.Role.GLOBAL_ADMIN || caller.getRole() == User.Role.SUPER_ADMIN;
        boolean companyAdmin = caller.getRole() == User.Role.COMPANY_ADMIN || caller.getRole() == User.Role.ADMIN;
        if (!platformAdmin && !caller.getId().equals(id) && !companyAdmin)
            throw new org.springframework.security.access.AccessDeniedException("You cannot edit this account");
        if (userDetails.getFullName() != null)
            user.setFullName(userDetails.getFullName());
        if (userDetails.getEmail() != null)
        {
            String email = userDetails.getEmail().trim().toLowerCase();
            if (userRepository.existsByEmail(email) && !email.equalsIgnoreCase(user.getEmail()))
                throw new RuntimeException("Email is already registered");
            user.setEmail(email);
        }
        if (userDetails.getMobile() != null)
            user.setMobile(userDetails.getMobile());
        if ((platformAdmin || companyAdmin) && userDetails.getPosition() != null)
            user.setPosition(userDetails.getPosition());
        if ((platformAdmin || companyAdmin) && userDetails.getDepartment() != null)
            user.setDepartment(userDetails.getDepartment());
        if ((platformAdmin || companyAdmin) && userDetails.getStatus() != null)
            user.setStatus(userDetails.getStatus());
        if ((platformAdmin || companyAdmin) && userDetails.getEmployeeId() != null)
            user.setEmployeeId(userDetails.getEmployeeId());
        user.setUpdatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    @Transactional
    public User updateCurrentUser(User userDetails) {
        return updateUser(getCurrentUser().getId(), userDetails);
    }

    /**
     * Change password — enforces the monthly limit (max 2/month) for EMPLOYEE role.
     *
     * For ADMIN / SUPER_ADMIN / GLOBAL_ADMIN roles the old simple behaviour
     * is preserved (no monthly limit).
     *
     * Called from POST /api/users/change-password (existing endpoint).
     * Also called internally — both paths go through here so the limit is
     * always respected regardless of which endpoint the frontend uses.
     */
    @Transactional
    public void changePassword(String oldPassword, String newPassword) {
        User currentUser = getCurrentUser();

        // ── EMPLOYEE: delegate to EmployeeLoginAccessService (enforces limit) ─
        if (currentUser.getRole() == User.Role.EMPLOYEE
                && employeeLoginAccessService != null) {
            // Pass newPassword as both newPassword and confirmPassword
            // (the old /api/users/change-password endpoint only takes 2 params)
            employeeLoginAccessService.changePasswordByEmployee(
                    oldPassword, newPassword, newPassword);
            return;
        }

        // ── ADMIN / SUPER_ADMIN / GLOBAL_ADMIN: simple change, no limit ───────
        if (!passwordEncoder.matches(oldPassword, currentUser.getPassword()))
            throw new RuntimeException("Old password is incorrect");

        if (passwordEncoder.matches(newPassword, currentUser.getPassword()))
            throw new RuntimeException(
                    "New password must be different from your current password.");

        if (newPassword.length() < 8)
            throw new RuntimeException(
                    "Password must be at least 8 characters long.");

        currentUser.setPassword(passwordEncoder.encode(newPassword));
        currentUser.setUpdatedAt(LocalDateTime.now());
        userRepository.save(currentUser);
    }

    @Transactional
    public void deleteUser(Long id) {
        User caller = getAuthenticatedUser();
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && caller.getRole() != User.Role.COMPANY_ADMIN && caller.getRole() != User.Role.ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("You cannot delete employee accounts");
        userRepository.delete(getUserById(id));
    }

    public List<User> getUsersByRole(String roleStr) {
        return scopeByCallerCompany(userRepository.findByRole(User.Role.valueOf(roleStr.toUpperCase())));
    }

    public List<User> getUsersByStatus(String statusStr) {
        return scopeByCallerCompany(userRepository.findByStatus(
                User.Status.valueOf(statusStr.toUpperCase())));
    }

    public List<User> searchUsers(String query) {
        return scopeByCallerCompany(userRepository.searchUsers(query));
    }

    public User getUserByEmail(String email) {
        User target = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException(
                        "User not found with email: " + email));
        User caller = getAuthenticatedUser();
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && (!java.util.Objects.equals(caller.getTenantCode(), target.getTenantCode())
                || !java.util.Objects.equals(caller.getCompanyId(), target.getCompanyId())))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");
        return target;
    }

    // ========== PROFILE PHOTO — CLOUDINARY ==========

    @Transactional
    public String uploadUserPhotoSimple(Long userId, MultipartFile file) {
        validateImageFile(file);
        User user = getUserById(userId);
        authorizePhotoAccess(user, true);
        try {
            String oldPublicId = user.getProfilePhotoPublicId();
            StorageCoordinator.UploadedAsset result = storageCoordinator.uploadCompanyFile(
                    user.getCompanyId(), StoragePathResolver.Category.EMPLOYEE_PROFILE,
                    file, 2L * 1024 * 1024, StorageCoordinator.Access.PUBLIC);
            user.setProfilePhotoUrl(result.secureUrl());
            user.setProfilePhotoPublicId(result.publicId());
            user.setUpdatedAt(LocalDateTime.now());
            userRepository.save(user);
            if (oldPublicId != null && !oldPublicId.equals(user.getProfilePhotoPublicId())) {
                storageCoordinator.deleteAfterCommit(oldPublicId, "image");
            }
            return user.getProfilePhotoUrl();
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to upload profile photo: " + e.getMessage());
        }
    }

    public String getUserPhotoUrl(Long userId) {
        User user = getUserById(userId);
        authorizePhotoAccess(user, false);
        return user.getProfilePhotoUrl();
    }

    @Transactional
    public void deleteUserPhotoSimple(Long userId) {
        User user = getUserById(userId);
        authorizePhotoAccess(user, true);
        if (user.getProfilePhotoUrl() != null) {
            String oldPublicId = user.getProfilePhotoPublicId();
            user.setProfilePhotoUrl(null);
            user.setProfilePhotoPublicId(null);
            user.setUpdatedAt(LocalDateTime.now());
            userRepository.save(user);
            storageCoordinator.deleteAfterCommit(oldPublicId, "image");
        }
    }

    // ========== OFFER LETTER — CLOUDINARY ==========

    @Transactional
    public String uploadOfferLetter(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new RuntimeException("Please select a file to upload");
        if (file.getSize() > 10 * 1024 * 1024)
            throw new RuntimeException("File size must be less than 10MB");
        String ct = file.getContentType();
        if (ct == null || (!ct.equals("application/pdf")
                && !ct.equals("image/jpeg") && !ct.equals("image/jpg")
                && !ct.equals("image/png")))
            throw new RuntimeException(
                    "Only PDF, JPEG, and PNG files are allowed for offer letters");

        User user = getUserById(userId);
        String tenantCode = user.getTenantCode() != null
                ? user.getTenantCode() : "global";

        if (user.getOfferLetterUrl() != null) {
            try {
                String url = user.getOfferLetterUrl();
                String afterUpload = url.substring(url.indexOf("/upload/") + 8);
                String withoutVersion = afterUpload.replaceFirst("v\\d+/", "");
                String publicId = withoutVersion.substring(
                        0, withoutVersion.lastIndexOf("."));
                cloudinaryService.delete(publicId);
            } catch (Exception ignored) { }
        }

        try {
            Map<String, Object> result = cloudinaryService.upload(
                    file, tenantCode, "offer_letters");
            user.setOfferLetterUrl(cloudinaryService.getSecureUrl(result));
            user.setOfferLetterUploaded(true);
            user.setUpdatedAt(LocalDateTime.now());
            userRepository.save(user);
            return user.getOfferLetterUrl();
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to upload offer letter: " + e.getMessage());
        }
    }

    @Transactional
    public void deleteOfferLetter(Long userId) {
        User user = getUserById(userId);
        if (user.getOfferLetterUrl() != null) {
            try {
                String url = user.getOfferLetterUrl();
                String afterUpload = url.substring(url.indexOf("/upload/") + 8);
                String withoutVersion = afterUpload.replaceFirst("v\\d+/", "");
                String publicId = withoutVersion.substring(
                        0, withoutVersion.lastIndexOf("."));
                cloudinaryService.delete(publicId);
            } catch (Exception ignored) { }
            user.setOfferLetterUrl(null);
            user.setOfferLetterUploaded(false);
            user.setUpdatedAt(LocalDateTime.now());
            userRepository.save(user);
        }
    }

    // ========== ADMIN METHODS ==========

    public List<User> getAdminsByTenantCompany(String tenantCode, Long companyId) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        if (companyId == null)
            throw new RuntimeException("Company ID is required");
        User caller = requireTenantAccess(tenantCode, false);
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && !java.util.Objects.equals(caller.getCompanyId(), companyId))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");
        return userRepository.findAdminsByTenantCompany(
                tenantCode.trim(), companyId);
    }

    @Transactional
    public Map<String, Object> createAdminForTenantCompany(String tenantCode, Long companyId,
                                                            Map<String, String> payload) {
        if (tenantCode == null || tenantCode.trim().isEmpty())
            throw new RuntimeException("Tenant code is required");
        if (companyId == null)
            throw new RuntimeException("Company ID is required");
        User caller = requireTenantAccess(tenantCode, true);
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && caller.getRole() != User.Role.COMPANY_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("You cannot create administrator accounts");
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && !java.util.Objects.equals(caller.getCompanyId(), companyId))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");

        String name      = payload.getOrDefault("name",     "").trim();
        String email     = payload.getOrDefault("email",    "").trim().toLowerCase();
        String password  = payload.getOrDefault("password", "").trim();
        String adminRole = payload.getOrDefault("role",     "").trim();

        if (name.isEmpty())      throw new RuntimeException("Name is required");
        if (email.isEmpty())     throw new RuntimeException("Email is required");
        if (adminRole.isEmpty()) throw new RuntimeException("Role is required");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))
            throw new RuntimeException("A valid email address is required");
        // The account setup email lets the administrator choose a password. Until
        // setup, store a unique unshared credential instead of asking the platform
        // admin to invent or transmit a reusable password.
        if (password.isEmpty()) password = UUID.randomUUID().toString();
        if (password.length() < 8) throw new RuntimeException("Password must be at least 8 characters");

        if (userRepository.existsByEmail(email)) throw new RuntimeException("Email is already registered");

        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(password));
        String mobile = payload.getOrDefault("mobile", "").trim();
        if (!mobile.isEmpty()) u.setMobile(mobile);
        u.setTenantCode(tenantCode.trim());
        u.setCompanyId(companyId);
        u.setRole(User.Role.ADMIN);
        u.setIsAdmin(true);
        u.setAdminRole(adminRole);
        u.setApproved(true);
        u.setStatus(User.Status.ACTIVE);
        u.setIsActive(true);
        u.setUpdatedAt(LocalDateTime.now());

        User created = userRepository.save(u);
        boolean emailSent = passwordResetService != null
                && passwordResetService.sendAccountSetupEmail(created);
        return Map.of("user", created, "emailSent", emailSent);
    }

    public boolean isEmailRegistered(String email) {
        return email != null && userRepository.existsByEmailIgnoreCase(email.trim());
    }

    @Transactional
    public boolean sendAdminAccountSetupEmail(String tenantCode, Long userId) {
        User caller = requireTenantAccess(tenantCode, true);
        if (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && caller.getRole() != User.Role.COMPANY_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("You cannot send administrator setup links");
        User admin = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new RuntimeException("Admin account not found"));
        if (admin.getRole() != User.Role.ADMIN
                || !tenantCode.equals(admin.getTenantCode())
                || (caller.getRole() != User.Role.GLOBAL_ADMIN && caller.getRole() != User.Role.SUPER_ADMIN
                && !java.util.Objects.equals(caller.getCompanyId(), admin.getCompanyId())))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");
        return passwordResetService != null && passwordResetService.sendAccountSetupEmail(admin);
    }

    // ========== PRIVATE HELPERS ==========

    private void validateImageFile(MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new RuntimeException("Please select a file to upload");
        if (file.getSize() > 2 * 1024 * 1024)
            throw new RuntimeException("File size must be 2 MB or smaller");
        String ct = file.getContentType();
        if (ct == null || !(ct.equalsIgnoreCase("image/jpeg")
                || ct.equalsIgnoreCase("image/jpg") || ct.equalsIgnoreCase("image/png")))
            throw new RuntimeException("Only JPG and PNG images are allowed");
        try (var input = file.getInputStream()) {
            byte[] header = input.readNBytes(8);
            boolean jpeg = header.length >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            boolean png = header.length == 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50 && header[2] == 0x4E
                    && header[3] == 0x47 && header[4] == 0x0D
                    && header[5] == 0x0A && header[6] == 0x1A
                    && header[7] == 0x0A;
            if (!jpeg && !png)
                throw new RuntimeException("The uploaded file is not a valid JPG or PNG image");
        } catch (java.io.IOException exception) {
            throw new RuntimeException("Unable to validate the uploaded image");
        }
    }

    private User getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal()))
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("User account not found"));
    }

    private User requireTenantAccess(String tenantCode, boolean write) {
        User caller = getAuthenticatedUser();
        User.Role role = caller.getRole();
        boolean platformAdmin = role == User.Role.GLOBAL_ADMIN || role == User.Role.SUPER_ADMIN;
        if (!platformAdmin && (caller.getTenantCode() == null || !caller.getTenantCode().equals(tenantCode)))
            throw new org.springframework.security.access.AccessDeniedException("Access denied: tenant mismatch");
        if (write && !(platformAdmin || role == User.Role.COMPANY_ADMIN || role == User.Role.ADMIN))
            throw new org.springframework.security.access.AccessDeniedException("Read-only access");
        return caller;
    }

    private List<User> scopeByCompany(List<User> users, String tenantCode) {
        User caller = requireTenantAccess(tenantCode, false);
        if (caller.getRole() == User.Role.GLOBAL_ADMIN || caller.getRole() == User.Role.SUPER_ADMIN)
            return users;
        return users.stream().filter(user -> java.util.Objects.equals(caller.getCompanyId(), user.getCompanyId())).toList();
    }

    private List<User> scopeByCallerCompany(List<User> users) {
        User caller = getAuthenticatedUser();
        if (caller.getRole() == User.Role.GLOBAL_ADMIN || caller.getRole() == User.Role.SUPER_ADMIN)
            return users;
        return users.stream().filter(user -> java.util.Objects.equals(caller.getTenantCode(), user.getTenantCode())
                && java.util.Objects.equals(caller.getCompanyId(), user.getCompanyId())).toList();
    }

    private void authorizePhotoAccess(User target, boolean write) {
        User caller = getAuthenticatedUser();
        User.Role role = caller.getRole();
        boolean platformAdmin = role == User.Role.GLOBAL_ADMIN || role == User.Role.SUPER_ADMIN;
        boolean sameCompany = caller.getTenantCode() != null
                && caller.getTenantCode().equals(target.getTenantCode())
                && java.util.Objects.equals(caller.getCompanyId(), target.getCompanyId());
        if (!platformAdmin && !sameCompany)
            throw new org.springframework.security.access.AccessDeniedException("Access denied: company mismatch");
        if (write && !platformAdmin
                && !(role == User.Role.COMPANY_ADMIN || role == User.Role.ADMIN || caller.getId().equals(target.getId())))
            throw new org.springframework.security.access.AccessDeniedException("You cannot change this profile photo");
    }
}
