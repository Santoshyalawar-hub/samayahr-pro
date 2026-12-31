package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.Document;
import com.samayahr.entity.HrDocument;
import com.samayahr.entity.User;
import com.samayahr.repository.DocumentRepository;
import com.samayahr.repository.HrDocumentRepository;
import com.samayahr.repository.UserRepository;
import com.samayahr.service.CloudinaryService;
import com.samayahr.service.UserService;
import com.samayahr.service.StorageCoordinator;
import com.samayahr.service.StoragePathResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class SignedDocumentController {

    @Autowired private HrDocumentRepository   hrDocRepo;
    @Autowired private DocumentRepository     documentRepository;
    @Autowired private CloudinaryService      cloudinaryService;
    @Autowired private UserService            userService;
    @Autowired private UserRepository         userRepository;
    @Autowired private PasswordEncoder        passwordEncoder;
    @Autowired private StorageCoordinator     storageCoordinator;

    // ─────────────────────────────────────────────────────────────────────────
    //  1. Upload signed PDF for an HR Document
    //     POST /api/signed-docs/hr/{docId}/upload
    // ─────────────────────────────────────────────────────────────────────────
    @PostMapping("/api/signed-docs/hr/{docId}/upload")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadSignedHrDoc(
            @PathVariable("docId") Long docId,
            @RequestHeader(value = "X-Tenant-Code", required = false) String tenantCode,
            @RequestParam("file") MultipartFile file) {
        try {
            User me = userService.getCurrentUser();

            HrDocument doc = hrDocRepo.findById(docId)
                    .orElseThrow(() -> new RuntimeException("HR document not found: " + docId));

            if (!doc.getEmployeeId().equals(me.getId()))
                throw new RuntimeException("Access denied: not your document");

            if (!java.util.Objects.equals(doc.getTenantCode(), me.getTenantCode())
                    || !java.util.Objects.equals(doc.getCompanyId(), me.getCompanyId()))
                throw new org.springframework.security.access.AccessDeniedException("Document is outside your company.");
            StorageCoordinator.UploadedAsset asset = storageCoordinator.uploadCompanyFile(
                    doc.getCompanyId(), StoragePathResolver.Category.HR_SIGNED_DOCUMENT,
                    file, 20L * 1024 * 1024, StorageCoordinator.Access.PRIVATE);
            storageCoordinator.deleteAfterCommit(doc.getSignedFilePublicId(),
                    doc.getSignedFileResourceType() == null ? "raw" : doc.getSignedFileResourceType(),
                    doc.getSignedFileAccessType() == null ? "upload" : doc.getSignedFileAccessType());
            String signedUrl = asset.secureUrl();
            String signedPublicId = asset.publicId();

            doc.setSignedFileUrl(signedUrl);
            doc.setSignedFilePublicId(signedPublicId);
            doc.setSignedFileResourceType(asset.resourceType());
            doc.setSignedFileAccessType("authenticated");
            doc.setSignedFileName(file.getOriginalFilename());
            doc.setSignedFileSize(file.getSize());
            doc.setUpdatedAt(LocalDateTime.now());
            hrDocRepo.save(doc);

            return ResponseEntity.ok(ApiResponse.success("Signed HR Document Uploaded",
                    Map.of("hasSignedFile", "true", "docId", docId.toString())));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Upload Failed: " + e.getMessage()));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  2. Upload signed file for My Uploads document
    //     POST /api/signed-docs/my/{docId}/upload
    //
    //  FIX: @PathVariable("docId") — explicit name so Spring 6 can resolve it
    //  without the -parameters compiler flag.
    //
    //  signerName accepted as optional @RequestParam so it is saved atomically
    //  with the upload in one DB call — no dependency on the PATCH succeeding.
    // ─────────────────────────────────────────────────────────────────────────
    @PostMapping("/api/signed-docs/my/{docId}/upload")
    public ResponseEntity<ApiResponse<Map<String, Object>>> uploadSignedMyDoc(
            @PathVariable("docId") Long docId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "signerName", required = false) String signerName) {
        try {
            User me = userService.getCurrentUser();

            Document doc = documentRepository.findById(docId)
                    .orElseThrow(() -> new RuntimeException("Document not found: " + docId));

            if (!doc.getUserId().equals(me.getId()))
                throw new RuntimeException("Access denied: not your document");

            StorageCoordinator.UploadedAsset asset = storageCoordinator.uploadCompanyFile(
                    me.getCompanyId(), StoragePathResolver.Category.EMPLOYEE_DOCUMENT,
                    file, 10L * 1024 * 1024, StorageCoordinator.Access.PRIVATE);
            storageCoordinator.deleteAfterCommit(doc.getSignedFilePublicId(),
                    doc.getSignedFileResourceType() == null ? "raw" : doc.getSignedFileResourceType(),
                    doc.getSignedFileAccessType() == null ? "upload" : doc.getSignedFileAccessType());

            String signedUrl = asset.secureUrl();
            String signedPublicId = asset.publicId();

            // Save ALL signed fields atomically in ONE db.save()
            // Even if the subsequent PATCH sign-status call fails,
            // the signature URL + flag are already persisted here.
            doc.setSignedFileUrl(signedUrl);
            doc.setSignedFilePublicId(signedPublicId);
            doc.setSignedFileResourceType(asset.resourceType());
            doc.setSignedFileAccessType("authenticated");
            doc.setSigned(Boolean.TRUE);
            doc.setSignedAt(LocalDateTime.now());

            // Resolve signer name: from request param > user full name > email
            String resolvedName;
            if (signerName != null && !signerName.isBlank()) {
                resolvedName = signerName.trim();
            } else if (me.getFullName() != null && !me.getFullName().isBlank()) {
                resolvedName = me.getFullName();
            } else {
                resolvedName = me.getEmail();
            }
            doc.setSignerName(resolvedName);

            documentRepository.save(doc);

            return ResponseEntity.ok(ApiResponse.success(
                    "Signed Document Uploaded And Persisted",
                    Map.of(
                            "hasSignedFile",  true,
                            "signed",         true,
                            "signerName",     resolvedName,
                            "signedAt",       doc.getSignedAt().toString(),
                            "docId",          docId.toString()
                    )
            ));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Upload Failed: " + e.getMessage()));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  3a. PATCH /api/documents/{docId}/sign
    //      Updates signerName / signedFileUrl after upload (optional extra call)
    // ─────────────────────────────────────────────────────────────────────────
    @PatchMapping("/api/documents/{docId}/sign")
    public ResponseEntity<ApiResponse<Map<String, Object>>> patchSign(
            @PathVariable("docId") Long docId,
            @RequestBody Map<String, Object> body) {
        return saveSignMetadata(docId, body);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  3b. PATCH /api/documents/{docId}/sign-status  (backward-compat alias)
    // ─────────────────────────────────────────────────────────────────────────
    @PatchMapping("/api/documents/{docId}/sign-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> patchSignStatus(
            @PathVariable("docId") Long docId,
            @RequestBody Map<String, Object> body) {
        return saveSignMetadata(docId, body);
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> saveSignMetadata(
            Long docId, Map<String, Object> body) {
        try {
            User me = userService.getCurrentUser();

            Document doc = documentRepository.findById(docId)
                    .orElseThrow(() -> new RuntimeException("Document not found: " + docId));

            if (!doc.getUserId().equals(me.getId()))
                throw new RuntimeException("Access denied: not your document");

            Object urlVal  = body.get("signedFileUrl");
            Object nameVal = body.get("signerName");

            if (urlVal != null && !urlVal.toString().isBlank())
                doc.setSignedFileUrl(urlVal.toString());

            String signerName = (nameVal != null && !nameVal.toString().isBlank())
                    ? nameVal.toString()
                    : (me.getFullName() != null && !me.getFullName().isBlank()
                            ? me.getFullName() : me.getEmail());

            doc.setSignerName(signerName);
            doc.setSigned(Boolean.TRUE);
            if (doc.getSignedAt() == null) doc.setSignedAt(LocalDateTime.now());

            documentRepository.save(doc);

            return ResponseEntity.ok(ApiResponse.success(
                    "Sign Metadata Saved",
                    Map.of(
                            "docId",         docId,
                            "hasSignedFile", doc.getSignedFileUrl() != null,
                            "signerName",    signerName,
                            "signed",        true,
                            "signedAt",      doc.getSignedAt().toString()
                    )
            ));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Failed To Save Sign Metadata: " + e.getMessage()));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  4. Verify identity before re-sign
    //     POST /api/signed-docs/verify-resign
    // ─────────────────────────────────────────────────────────────────────────
    @PostMapping("/api/signed-docs/verify-resign")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyResign(
            @RequestBody Map<String, String> body) {
        try {
            String email    = body.getOrDefault("email",    "").trim();
            String password = body.getOrDefault("password", "").trim();

            if (email.isEmpty() || password.isEmpty())
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Email And Password Are Required."));

            User currentUser = userService.getCurrentUser();

            if (!currentUser.getEmail().equalsIgnoreCase(email))
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Email Does Not Match Your Account."));

            if (!passwordEncoder.matches(password, currentUser.getPassword()))
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Incorrect Password. Please Try Again."));

            return ResponseEntity.ok(ApiResponse.success(
                    "Identity Verified. You Can Now Re-Sign.",
                    Map.of(
                            "verified",   true,
                            "employeeId", currentUser.getId(),
                            "name",       currentUser.getFullName() != null
                                    ? currentUser.getFullName() : ""
                    )
            ));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Verification Failed: " + e.getMessage()));
        }
    }
}
