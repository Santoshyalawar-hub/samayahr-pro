package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.service.EmailManagementService.TemplateInput;
import com.samayahr.service.PlatformEmailManagementService;
import com.samayahr.service.PlatformEmailManagementService.PlatformSendInput;
import com.samayahr.service.SaasEmailRetryScheduler;
import com.samayahr.service.SubscriptionReminderService;
import com.samayahr.entity.EmailCommunication;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

@RestController
@RequestMapping("/api/global-admin/email")
public class PlatformEmailController {
    private final PlatformEmailManagementService platform;
    private final SaasEmailRetryScheduler retries;
    private final SubscriptionReminderService reminders;
    public PlatformEmailController(PlatformEmailManagementService platform, SaasEmailRetryScheduler retries, SubscriptionReminderService reminders) { this.platform = platform; this.retries = retries; this.reminders = reminders; }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> companies() {
        return ResponseEntity.ok(ApiResponse.success("Registered Companies Fetched", platform.companies()));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> templates() {
        return ResponseEntity.ok(ApiResponse.success("Platform Templates Fetched", platform.templates()));
    }

    @PostMapping("/templates")
    public ResponseEntity<ApiResponse<Map<String, Object>>> create(@RequestBody TemplateInput request) {
        return ResponseEntity.ok(ApiResponse.success("Platform Template Saved", platform.saveTemplate(request, null)));
    }

    @PutMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> update(@PathVariable Long id, @RequestBody TemplateInput request) {
        return ResponseEntity.ok(ApiResponse.success("Platform Template Updated", platform.saveTemplate(request, id)));
    }

    @DeleteMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        platform.deleteTemplate(id); return ResponseEntity.ok(ApiResponse.success("Platform Template Deleted", null));
    }

    @DeleteMapping("/communications/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCommunication(@PathVariable Long id) {
        platform.deleteCommunication(id);
        return ResponseEntity.ok(ApiResponse.success("Email History Entry Deleted", null));
    }

    @PostMapping("/send")
    public ResponseEntity<ApiResponse<Map<String, Object>>> send(@RequestBody PlatformSendInput request) {
        return sendResult(platform.send(request));
    }

    @PostMapping(value = "/send/with-attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendWithAttachments(
            @RequestPart("message") PlatformSendInput request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return sendResult(platform.send(request, files));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> sendResult(Map<String, Object> result) {
        boolean allSubmitted = ((List<?>) result.get("results")).stream().allMatch(row -> "SUBMITTED".equals(((Map<?, ?>) row).get("status")));
        return ResponseEntity.ok(ApiResponse.success(allSubmitted ? "Provider submission confirmed for all recipients" : "One or more provider submissions failed", result));
    }

    @PostMapping("/communications/{id}/retry")
    public ResponseEntity<ApiResponse<Map<String, Object>>> retry(@PathVariable Long id) {
        try {
            EmailCommunication record = retriesFor(id);
            String message = "SUBMITTED".equals(record.getStatus()) ? "Provider accepted the retry submission" : "Retry was attempted but provider submission failed";
            return ResponseEntity.ok(ApiResponse.success(message, Map.of("id", record.getId(), "status", record.getStatus(), "attemptCount", record.getAttemptCount())));
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(ApiResponse.error(error.getMessage()));
        } catch (RuntimeException error) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error("Email Retry Could Not Be Submitted."));
        }
    }

    private EmailCommunication retriesFor(Long id) {
        // The reminder service validates the stored company, expiry cycle and recipient before sending.
        try { return reminders.retryById(id); }
        catch (IllegalArgumentException notReminder) {
            if (notReminder.getMessage() != null && notReminder.getMessage().contains("Only failed subscription reminders")) return retries.retryNow(id);
            throw notReminder;
        }
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<Map<String, Object>>> settings() {
        return ResponseEntity.ok(ApiResponse.success("Platform Email Settings Fetched", platform.settings()));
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
