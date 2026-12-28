package com.samayahr.controller;

import com.samayahr.entity.PlatformMaintenanceSettings;
import com.samayahr.service.PlatformMaintenanceService;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MaintenanceController {
    private final PlatformMaintenanceService service;
    public MaintenanceController(PlatformMaintenanceService service) { this.service = service; }

    @GetMapping("/api/platform/maintenance/status")
    public Map<String, Object> status() { return Map.of("success", true, "data", service.current()); }

    @PutMapping("/api/global-admin/maintenance")
    public ResponseEntity<?> update(@RequestBody Map<String, Object> body, Authentication authentication) {
        try {
            boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
            String message = body.get("message") == null ? null : body.get("message").toString();
            LocalDateTime completion = body.get("estimatedCompletionAt") == null || body.get("estimatedCompletionAt").toString().isBlank()
                    ? null : LocalDateTime.parse(body.get("estimatedCompletionAt").toString());
            PlatformMaintenanceSettings saved = service.update(enabled, message, completion, authentication.getName());
            return ResponseEntity.ok(Map.of("success", true, "data", saved));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
