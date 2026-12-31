package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.service.EmailManagementService;
import com.samayahr.service.EmailManagementService.ComposeInput;
import com.samayahr.service.EmailManagementService.SmtpConfig;
import com.samayahr.service.EmailManagementService.TemplateInput;
import com.samayahr.service.EmailManagementService.PermissionInput;
import com.samayahr.service.EmailManagementService.AccountProfileInput;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.beans.factory.annotation.Value;

@RestController
@RequestMapping("/api/email")
public class EmailManagementController {
    private final EmailManagementService email;
    @Value("${app.base-url:http://localhost:3000}") private String appBaseUrl;
    public EmailManagementController(EmailManagementService email) { this.email = email; }

    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> accounts() {
        return ResponseEntity.ok(ApiResponse.success("Sender Accounts Fetched", email.listAccounts()));
    }

    @PostMapping("/accounts/smtp")
    public ResponseEntity<ApiResponse<Map<String, Object>>> saveSmtp(@Valid @RequestBody SmtpConfig request) {
        return ResponseEntity.ok(ApiResponse.success("Smtp Sender Saved. Verify The Connection Before Sending.", email.saveSmtp(request)));
    }

    @PostMapping("/accounts/smtp/test")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testSmtp(@Valid @RequestBody SmtpConfig request) {
        return ResponseEntity.ok(ApiResponse.success("Smtp Connection Verified", email.testSmtp(request)));
    }

    @PostMapping("/accounts/{id}/verify")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verify(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Sender Verified", email.verifyAccount(id)));
    }

    @PutMapping("/accounts/{id}/profile")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateAccountProfile(@PathVariable Long id, @RequestBody AccountProfileInput request) {
        return ResponseEntity.ok(ApiResponse.success("Sender Profile Updated", email.updateAccountProfile(id, request)));
    }

    @PostMapping("/accounts/{id}/default")
    public ResponseEntity<ApiResponse<Map<String, Object>>> setDefault(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Default Sender Updated", email.setDefault(id)));
    }

    @DeleteMapping("/accounts/{id}")
    public ResponseEntity<ApiResponse<Void>> disconnect(@PathVariable Long id) {
        email.disconnect(id); return ResponseEntity.ok(ApiResponse.success("Sender Disconnected", null));
    }

    @GetMapping("/oauth/google/start")
    public ResponseEntity<ApiResponse<Map<String, String>>> googleStart(@RequestParam(defaultValue = "Company Gmail") String displayName) {
        return ResponseEntity.ok(ApiResponse.success("Continue To Google To Authorize Gmail Sending", Map.of("authorizationUrl", email.startGoogleOAuth(displayName))));
    }

    @GetMapping("/oauth/google/callback")
    public RedirectView googleCallback(@RequestParam(required = false) String code, @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        if (error != null || code == null || state == null) return new RedirectView(appBaseUrl.replaceAll("/+$", "") + "/?page=sa_email&email_connect=failed", true, false);
        try { return new RedirectView(email.completeGoogleOAuth(state, code), true, false); }
        catch (RuntimeException e) { return new RedirectView(appBaseUrl.replaceAll("/+$", "") + "/?page=sa_email&email_connect=failed", true, false); }
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> templates() {
        return ResponseEntity.ok(ApiResponse.success("Email Templates Fetched", email.listTemplates()));
    }

    @PostMapping("/templates")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createTemplate(@Valid @RequestBody TemplateInput request) {
        return ResponseEntity.ok(ApiResponse.success("Email Template Saved", email.saveTemplate(request, null)));
    }

    @PutMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateTemplate(@PathVariable Long id, @Valid @RequestBody TemplateInput request) {
        return ResponseEntity.ok(ApiResponse.success("Email Template Updated", email.saveTemplate(request, id)));
    }

    @DeleteMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(@PathVariable Long id) {
        email.deleteTemplate(id); return ResponseEntity.ok(ApiResponse.success("Email Template Deleted", null));
    }

    @GetMapping("/permissions")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> permissions() {
        return ResponseEntity.ok(ApiResponse.success("Email Permissions Fetched", email.rolePermissions()));
    }

    @PutMapping("/permissions")
    public ResponseEntity<ApiResponse<Map<String, Object>>> savePermission(@Valid @RequestBody PermissionInput request) {
        return ResponseEntity.ok(ApiResponse.success("Email Permission Updated", email.saveRolePermission(request)));
    }

    @GetMapping("/employees")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> employees() {
        return ResponseEntity.ok(ApiResponse.success("Company Employees Fetched", email.listEmployees()));
    }

    @GetMapping("/drafts")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> drafts() {
        return ResponseEntity.ok(ApiResponse.success("Email Drafts Fetched", email.drafts()));
    }

    @PostMapping(value = "/drafts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> createDraft(@RequestPart("message") ComposeInput request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ResponseEntity.ok(ApiResponse.success("Draft Saved", email.saveDraft(request, files, null)));
    }

    @PutMapping(value = "/drafts/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateDraft(@PathVariable Long id, @RequestPart("message") ComposeInput request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ResponseEntity.ok(ApiResponse.success("Draft Updated", email.saveDraft(request, files, id)));
    }

    @DeleteMapping("/drafts/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDraft(@PathVariable Long id) {
        email.deleteDraft(id); return ResponseEntity.ok(ApiResponse.success("Draft Deleted", null));
    }

    @PostMapping(value = "/send", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> send(@RequestPart("message") ComposeInput request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        Map<String, Object> result = email.send(request, files, null);
        String status = String.valueOf(result.get("status"));
        return ResponseEntity.ok(ApiResponse.success("Sent".equals(status) ? "Email submitted to provider" : "Email could not be submitted", result));
    }

    @PostMapping(value = "/drafts/{id}/send", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendDraft(@PathVariable Long id, @RequestPart("message") ComposeInput request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        Map<String, Object> result = email.send(request, files, id);
        String status = String.valueOf(result.get("status"));
        return ResponseEntity.ok(ApiResponse.success("Sent".equals(status) ? "Email submitted to provider" : "Email could not be submitted", result));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> history() {
        return ResponseEntity.ok(ApiResponse.success("Email History Fetched", email.history()));
    }

    @GetMapping("/messages/{messageId}/attachments/{attachmentId}")
    public ResponseEntity<ByteArrayResource> attachment(@PathVariable Long messageId, @PathVariable Long attachmentId) {
        EmailManagementService.AttachmentDownload file = email.downloadAttachment(messageId, attachmentId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.fileName().replace("\"", "_") + "\"")
            .body(new ByteArrayResource(file.content()));
    }

    @DeleteMapping("/drafts/{messageId}/attachments/{attachmentId}")
    public ResponseEntity<ApiResponse<Void>> removeDraftAttachment(@PathVariable Long messageId, @PathVariable Long attachmentId) {
        email.removeDraftAttachment(messageId, attachmentId);
        return ResponseEntity.ok(ApiResponse.success("Draft Attachment Removed", null));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> badRequest(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(ApiResponse.error(error.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiResponse<Void>> providerFailure(IllegalStateException error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(error.getMessage()));
    }
}
