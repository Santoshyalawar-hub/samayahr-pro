package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.service.EmailManagementService.TemplateInput;
import com.samayahr.service.PlatformEmailManagementService;
import com.samayahr.service.PlatformEmailManagementService.PlatformSendInput;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/global-admin/email")
public class PlatformEmailController {
    private final PlatformEmailManagementService platform;
    public PlatformEmailController(PlatformEmailManagementService platform) { this.platform = platform; }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> companies() {
        return ResponseEntity.ok(ApiResponse.success("Registered companies fetched", platform.companies()));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> templates() {
        return ResponseEntity.ok(ApiResponse.success("Platform templates fetched", platform.templates()));
    }

    @PostMapping("/templates")
    public ResponseEntity<ApiResponse<Map<String, Object>>> create(@RequestBody TemplateInput request) {
        return ResponseEntity.ok(ApiResponse.success("Platform template saved", platform.saveTemplate(request, null)));
    }

    @PutMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> update(@PathVariable Long id, @RequestBody TemplateInput request) {
        return ResponseEntity.ok(ApiResponse.success("Platform template updated", platform.saveTemplate(request, id)));
    }

    @DeleteMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        platform.deleteTemplate(id); return ResponseEntity.ok(ApiResponse.success("Platform template deleted", null));
    }

    @PostMapping("/send")
    public ResponseEntity<ApiResponse<Map<String, Object>>> send(@RequestBody PlatformSendInput request) {
        Map<String, Object> result = platform.send(request);
        boolean allSubmitted = ((List<?>) result.get("results")).stream().allMatch(row -> "SUBMITTED".equals(((Map<?, ?>) row).get("status")));
        return ResponseEntity.ok(ApiResponse.success(allSubmitted ? "Provider submission confirmed for all recipients" : "One or more provider submissions failed", result));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<Map<String, Object>>> settings() {
        return ResponseEntity.ok(ApiResponse.success("Platform email settings fetched", platform.settings()));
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
