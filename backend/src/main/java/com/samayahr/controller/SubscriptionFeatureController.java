package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.User;
import com.samayahr.repository.UserRepository;
import com.samayahr.service.SubscriptionFeatureService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SubscriptionFeatureController {
    private final SubscriptionFeatureService service;
    private final UserRepository users;
    public SubscriptionFeatureController(SubscriptionFeatureService service, UserRepository users) { this.service = service; this.users = users; }

    @GetMapping("/global-admin/plans") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> plans() { return ResponseEntity.ok(ApiResponse.success("Plans", service.listPlans())); }
    @PostMapping("/global-admin/plans") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> create(@RequestBody Map<String,String> body) { return ResponseEntity.ok(ApiResponse.success("Plan created", service.createPlan(body.get("name")))); }
    @GetMapping("/global-admin/plans/{planKey}/features") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> features(@PathVariable String planKey) { return ResponseEntity.ok(ApiResponse.success("Plan features", service.planFeatures(planKey))); }
    @PutMapping("/global-admin/plans/{planKey}/features") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> save(@PathVariable String planKey, @RequestBody Map<String,Boolean> config) { return ResponseEntity.ok(ApiResponse.success("Plan features saved", service.savePlanFeatures(planKey, config))); }

    @GetMapping("/entitlements")
    public ResponseEntity<ApiResponse<?>> entitlements(Authentication authentication) {
        User user = users.findByEmail(authentication.getName()).orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));
        if (user.getTenantCode() == null || user.getTenantCode().isBlank()) throw new IllegalArgumentException("No company is associated with this account");
        return ResponseEntity.ok(ApiResponse.success("Company entitlements", service.companyEntitlements(user.getTenantCode())));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<?>> badRequest(IllegalArgumentException error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(error.getMessage()));
    }
}
