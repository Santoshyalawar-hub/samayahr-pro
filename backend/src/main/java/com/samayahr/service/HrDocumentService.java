package com.samayahr.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.samayahr.dto.request.SignDocumentRequest;
import com.samayahr.entity.HrDocument;
import com.samayahr.entity.User;
import com.samayahr.repository.HrDocumentRepository;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Business logic for HR document lifecycle:
 *  1. Admin uploads document for employee
 *  2. Employee views and digitally signs it
 *  3. Signed copy stored on Cloudinary
 *  4. Admin can view signed status and download signed copy
 */
@Service
public class HrDocumentService {

    @Autowired private HrDocumentRepository hrDocRepo;
    @Autowired private UserService          userService;
    @Autowired private CloudinaryService    cloudinaryService;
    @Autowired private StorageCoordinator   storageCoordinator;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");

    // ── Admin: upload HR document for an employee ─────────────────────────────

    @Transactional
    public HrDocument adminUploadDocument(
            Long adminId,
            String tenantCode,
            Long companyId,
            Long employeeId,
            String docTypeStr,
            String title,
            String notes,
            Boolean requiresSignature,
            String signByDateStr,
            MultipartFile file) throws Exception {

        // Validate file
        if (file == null || file.isEmpty())
            throw new RuntimeException("File cannot be empty");
        if (file.getSize() > 15 * 1024 * 1024)
            throw new RuntimeException("File size must be under 15 MB");

        String ct = file.getContentType();
        if (ct == null || (!ct.equals("application/pdf")
                && !ct.startsWith("image/")))
            throw new RuntimeException("Only PDF and image files are allowed");

        // Validate employee belongs to tenant
        User employee = userService.getUserById(employeeId);
        if (!tenantCode.equals(employee.getTenantCode()))
            throw new RuntimeException("Employee does not belong to this tenant");

        // Map docType
        HrDocument.HrDocType docType;
        try {
            docType = HrDocument.HrDocType.valueOf(docTypeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid document type: " + docTypeStr);
        }

        // Upload to Cloudinary — folder: hrms/{tenant}/hr_documents/{docType}/
        if (employee.getCompanyId() == null || !java.util.Objects.equals(companyId, employee.getCompanyId()))
            throw new org.springframework.security.access.AccessDeniedException("Employee does not belong to this company.");
        StoragePathResolver.Category category = switch (docType) {
            case OFFER_LETTER -> StoragePathResolver.Category.HR_OFFER_LETTER;
            case APPOINTMENT_LETTER -> StoragePathResolver.Category.HR_APPOINTMENT_LETTER;
            case EXPERIENCE_CERTIFICATE -> StoragePathResolver.Category.HR_EXPERIENCE_LETTER;
            case RELIEVING_LETTER -> StoragePathResolver.Category.HR_RELIEVING_LETTER;
            case POLICY_DOCUMENT -> StoragePathResolver.Category.HR_POLICY;
            default -> StoragePathResolver.Category.HR_DOCUMENT;
        };
        StorageCoordinator.UploadedAsset result = storageCoordinator.uploadCompanyFile(
                employee.getCompanyId(), category, file, 15L * 1024 * 1024,
                StorageCoordinator.Access.PRIVATE);

        HrDocument doc = new HrDocument();
        doc.setTenantCode(tenantCode);
        doc.setCompanyId(companyId);
        doc.setEmployeeId(employeeId);
        doc.setUploadedByAdminId(adminId);
        doc.setDocType(docType);
        doc.setTitle(title != null ? title.trim() : docType.name().replace("_", " "));
        doc.setNotes(notes);
        doc.setRequiresSignature(requiresSignature != null ? requiresSignature : true);
        doc.setOriginalFileUrl(result.secureUrl());
        doc.setOriginalFilePublicId(result.publicId());
        doc.setOriginalFileResourceType(result.resourceType());
        doc.setOriginalFileAccessType("authenticated");
        doc.setOriginalFileName(result.originalFilename());
        doc.setOriginalFileSize(result.sizeBytes());
        doc.setStatus(HrDocument.HrDocStatus.PENDING_SIGNATURE);

        if (signByDateStr != null && !signByDateStr.isBlank()) {
            try {
                doc.setSignByDate(LocalDateTime.parse(signByDateStr));
            } catch (Exception ignored) { /* optional field — skip if malformed */ }
        }

        return hrDocRepo.save(doc);
    }

    // ── Employee: sign a document ─────────────────────────────────────────────

    @Transactional
    public HrDocument signDocument(Long docId,
                                    Long employeeId,
                                    String tenantCode,
                                    SignDocumentRequest req,
                                    HttpServletRequest httpReq) throws Exception {

        HrDocument doc = hrDocRepo.findById(docId)
                .orElseThrow(() -> new RuntimeException("Document not found"));

        // Security: employee can only sign their own docs in their tenant
        if (!doc.getEmployeeId().equals(employeeId))
            throw new RuntimeException("Access denied: not your document");
        if (!doc.getTenantCode().equals(tenantCode))
            throw new RuntimeException("Access denied: tenant mismatch");
        if (doc.getStatus() == HrDocument.HrDocStatus.SIGNED)
            throw new RuntimeException("Document is already signed");

        // Store signature data (PNG data-URL) for audit trail
        doc.setSignatureData(req.getSignatureData());
        doc.setSignerName(req.getSignerName());
        doc.setSigningIp(getClientIp(httpReq));
        doc.setSignedAt(LocalDateTime.now());
        doc.setUpdatedAt(LocalDateTime.now());
        doc.setStatus(HrDocument.HrDocStatus.SIGNED);

        // If employee sent back a signed file (PDF with embedded signature),
        // upload that to Cloudinary as the signed copy
        if (req.getSignedFileBase64() != null && !req.getSignedFileBase64().isBlank()) {
            try {
                byte[] fileBytes = Base64.getDecoder().decode(
                        req.getSignedFileBase64().replaceAll("^data:[^;]+;base64,", ""));

                // Use Cloudinary raw upload for PDFs
                String folder = "hr_documents/signed/" +
                        doc.getDocType().name().toLowerCase();

                Map<String, Object> result = cloudinaryService.uploadRawBytes(
                        fileBytes,
                        req.getSignedFileType() != null
                                ? req.getSignedFileType() : "image/png",
                        req.getSignedFileName() != null
                                ? req.getSignedFileName()
                                : "signed_" + doc.getOriginalFileName(),
                        tenantCode,
                        folder);

                deleteCloudinaryFile(doc.getSignedFilePublicId(), doc.getSignedFileResourceType(), doc.getSignedFileAccessType());

                doc.setSignedFileUrl(cloudinaryService.getSecureUrl(result));
                doc.setSignedFilePublicId(cloudinaryService.getPublicId(result));
                doc.setSignedFileResourceType("application/pdf".equals(req.getSignedFileType()) ? "raw" : "image");
                doc.setSignedFileAccessType("authenticated");
                doc.setSignedFileName(req.getSignedFileName());
                doc.setSignedFileSize((long) fileBytes.length);
            } catch (Exception e) {
                // Don't fail the sign operation if signed-file upload fails;
                // signature data is already saved as audit record
                System.err.println("Signed file upload failed (non-critical): " + e.getMessage());
            }
        }

        return hrDocRepo.save(doc);
    }

    // ── Employee: acknowledge (for docs that don't require signature) ─────────

    @Transactional
    public HrDocument acknowledgeDocument(Long docId, Long employeeId,
                                           String tenantCode) {
        HrDocument doc = getAndValidateEmployeeDoc(docId, employeeId, tenantCode);
        doc.setStatus(HrDocument.HrDocStatus.ACKNOWLEDGED);
        doc.setSignedAt(LocalDateTime.now());
        doc.setUpdatedAt(LocalDateTime.now());
        return hrDocRepo.save(doc);
    }

    // ── Read: employee view ───────────────────────────────────────────────────

    public List<Map<String, Object>> getMyHrDocuments(Long employeeId,
                                                        String tenantCode) {
        return hrDocRepo
                .findByEmployeeIdAndTenantCodeOrderByCreatedAtDesc(employeeId, tenantCode)
                .stream()
                .map(this::toResponseMap)
                .collect(Collectors.toList());
    }

    public long countMyPendingSignatures(Long employeeId, String tenantCode) {
        return hrDocRepo.countPendingForEmployee(employeeId, tenantCode);
    }

    public HrDocumentFile getFileForCurrentUser(Long docId, String kind) throws java.io.IOException {
        User actor = userService.getCurrentUser();
        HrDocument doc = hrDocRepo.findById(docId).orElseThrow(() -> new IllegalArgumentException("HR document not found"));
        if (actor.getRole() == User.Role.EMPLOYEE) {
            if (!java.util.Objects.equals(actor.getId(), doc.getEmployeeId())
                    || !java.util.Objects.equals(actor.getTenantCode(), doc.getTenantCode()))
                throw new org.springframework.security.access.AccessDeniedException("This document is not assigned to your account.");
        } else if (actor.getRole() != User.Role.GLOBAL_ADMIN) {
            if (!java.util.Objects.equals(actor.getTenantCode(), doc.getTenantCode())
                    || !java.util.Objects.equals(actor.getCompanyId(), doc.getCompanyId())
                    || (actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN && actor.getRole() != User.Role.SUPER_ADMIN))
                throw new org.springframework.security.access.AccessDeniedException("This document is outside your company.");
        }
        boolean signed = "signed".equalsIgnoreCase(kind);
        String publicId = signed ? doc.getSignedFilePublicId() : doc.getOriginalFilePublicId();
        String url = signed ? doc.getSignedFileUrl() : doc.getOriginalFileUrl();
        String resourceType = signed ? doc.getSignedFileResourceType() : doc.getOriginalFileResourceType();
        String accessType = signed ? doc.getSignedFileAccessType() : doc.getOriginalFileAccessType();
        String name = signed ? doc.getSignedFileName() : doc.getOriginalFileName();
        if (url == null || url.isBlank()) throw new IllegalArgumentException("The requested file is not available.");
        if (publicId != null && !publicId.isBlank()) {
            if (resourceType == null) resourceType = url.toLowerCase(java.util.Locale.ROOT).contains(".pdf") ? "raw" : "image";
            if (accessType == null) accessType = "upload";
            String format = "image".equals(resourceType) && name != null && name.lastIndexOf('.') > 0
                    ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT) : null;
            url = cloudinaryService.signedDeliveryUrl(publicId, resourceType, accessType, format);
        }
        byte[] bytes = cloudinaryService.downloadDeliveryUrl(url, 20L * 1024 * 1024);
        String type = name != null && name.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")
                ? "application/pdf" : name != null && name.toLowerCase(java.util.Locale.ROOT).endsWith(".png")
                ? "image/png" : name != null && (name.toLowerCase(java.util.Locale.ROOT).endsWith(".jpg") || name.toLowerCase(java.util.Locale.ROOT).endsWith(".jpeg"))
                ? "image/jpeg" : "application/octet-stream";
        return new HrDocumentFile(bytes, name == null ? "hr-document" : name, type);
    }

    public record HrDocumentFile(byte[] bytes, String fileName, String fileType) {}

    // ── Read: admin view ──────────────────────────────────────────────────────

    /**
     * Returns all HR docs grouped by employee for the admin documents dashboard.
     * Merged into the same structure used by AdminDocuments.jsx so no UI changes needed.
     */
    public List<Map<String, Object>> getHrDocsGroupedByEmployee(String tenantCode,
                                                                  Long companyId) {
        List<HrDocument> allDocs = hrDocRepo.findByTenantAndCompany(tenantCode, companyId);

        Map<Long, List<HrDocument>> byEmployee = allDocs.stream()
                .collect(Collectors.groupingBy(HrDocument::getEmployeeId));

        List<Map<String, Object>> result = new ArrayList<>();

        for (Map.Entry<Long, List<HrDocument>> entry : byEmployee.entrySet()) {
            try {
                User emp = userService.getUserById(entry.getKey());
                if (!tenantCode.equals(emp.getTenantCode())) continue;

                Map<String, Object> empData = new HashMap<>();
                empData.put("id",    emp.getId().toString());
                empData.put("name",  emp.getFullName());
                empData.put("email", emp.getEmail());
                empData.put("hrDocuments", entry.getValue().stream()
                        .map(this::toResponseMap)
                        .collect(Collectors.toList()));
                result.add(empData);
            } catch (Exception ignored) { }
        }

        result.sort((a, b) ->
                ((String) a.get("name")).compareToIgnoreCase((String) b.get("name")));

        return result;
    }

    /** Get all HR docs for a single employee (admin view) */
    public List<Map<String, Object>> getHrDocsForEmployee(Long employeeId,
                                                            String tenantCode,
                                                            Long companyId) {
        return hrDocRepo
                .findByEmployeeIdAndTenantCodeAndCompanyIdOrderByCreatedAtDesc(
                        employeeId, tenantCode, companyId)
                .stream()
                .map(this::toResponseMap)
                .collect(Collectors.toList());
    }

    // ── Admin: delete HR document ─────────────────────────────────────────────

    @Transactional
    public void adminDeleteHrDocument(Long docId, String tenantCode) {
        HrDocument doc = hrDocRepo.findById(docId)
                .orElseThrow(() -> new RuntimeException("Document not found"));
        if (!doc.getTenantCode().equals(tenantCode))
            throw new RuntimeException("Access denied");

        deleteCloudinaryFile(doc.getOriginalFilePublicId(), doc.getOriginalFileResourceType(), doc.getOriginalFileAccessType());
        deleteCloudinaryFile(doc.getSignedFilePublicId(), doc.getSignedFileResourceType(), doc.getSignedFileAccessType());
        hrDocRepo.delete(doc);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private HrDocument getAndValidateEmployeeDoc(Long docId, Long employeeId,
                                                  String tenantCode) {
        HrDocument doc = hrDocRepo.findById(docId)
                .orElseThrow(() -> new RuntimeException("Document not found"));
        if (!doc.getEmployeeId().equals(employeeId))
            throw new RuntimeException("Access denied: not your document");
        if (!doc.getTenantCode().equals(tenantCode))
            throw new RuntimeException("Access denied: tenant mismatch");
        return doc;
    }

    private Map<String, Object> toResponseMap(HrDocument doc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id",                doc.getId());
        m.put("docType",           doc.getDocType().name());
        m.put("title",             doc.getTitle());
        m.put("notes",             doc.getNotes());
        m.put("status",            doc.getStatus().name());
        m.put("requiresSignature", doc.getRequiresSignature());
        m.put("signerName",        doc.getSignerName());
        m.put("signedAt",          doc.getSignedAt() != null
                ? doc.getSignedAt().format(FMT) : null);
        m.put("signByDate",        doc.getSignByDate() != null
                ? doc.getSignByDate().format(FMT) : null);
        m.put("createdAt",         doc.getCreatedAt().format(FMT));
        m.put("uploadedByAdminId", doc.getUploadedByAdminId());
        m.put("employeeId",        doc.getEmployeeId());

        // Original file
        m.put("originalFileUrl",   null);
        m.put("hasOriginalFile",   doc.getOriginalFileUrl() != null && !doc.getOriginalFileUrl().isBlank());
        m.put("originalFileName",  doc.getOriginalFileName());
        m.put("originalFileSize",  formatSize(doc.getOriginalFileSize()));

        // Signed file (null if not yet signed)
        m.put("signedFileUrl",     null);
        m.put("hasSignedFile",     doc.getSignedFileUrl() != null && !doc.getSignedFileUrl().isBlank());
        m.put("signedFileName",    doc.getSignedFileName());
        m.put("signedFileSize",    formatSize(doc.getSignedFileSize()));

        // Signature image for display
        m.put("hasSignatureImage", doc.getSignatureData() != null);

        return m;
    }

    private void deleteCloudinaryFile(String publicId, String resourceType, String accessType) {
        if (publicId != null && !publicId.isBlank()) {
            try {
                if ("authenticated".equalsIgnoreCase(accessType))
                    cloudinaryService.deleteAuthenticated(publicId, resourceType == null ? "raw" : resourceType);
                else cloudinaryService.delete(publicId);
            }
            catch (Exception e) {
                System.err.println("Cloudinary delete failed [" + publicId + "]: " + e.getMessage());
            }
        }
    }

    private String formatSize(Long bytes) {
        if (bytes == null || bytes == 0) return "—";
        if (bytes < 1024)               return bytes + " B";
        if (bytes < 1024 * 1024)        return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private String getClientIp(HttpServletRequest req) {
        if (req == null) return null;
        String xff = req.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim()
                : req.getRemoteAddr();
    }
}
