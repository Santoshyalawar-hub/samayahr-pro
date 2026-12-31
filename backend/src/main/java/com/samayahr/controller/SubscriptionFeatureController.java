package com.samayahr.controller;

import com.samayahr.dto.response.ApiResponse;
import com.samayahr.entity.User;
import com.samayahr.repository.UserRepository;
import com.samayahr.service.SubscriptionFeatureService;
import com.samayahr.service.UserService;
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
    private final UserService userService;
    public SubscriptionFeatureController(SubscriptionFeatureService service, UserRepository users, UserService userService) { this.service = service; this.users = users; this.userService = userService; }

    @GetMapping("/global-admin/plans") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> plans() { return ResponseEntity.ok(ApiResponse.success("Plans", service.listPlans())); }
    @PostMapping("/global-admin/plans") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> create(@RequestBody Map<String,String> body) { return ResponseEntity.ok(ApiResponse.success("Plan Created", service.createPlan(body.get("name")))); }
    @PatchMapping("/global-admin/plans/{planKey}/status") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> setPlanActive(@PathVariable String planKey, @RequestBody Map<String,Boolean> body) {
        return ResponseEntity.ok(ApiResponse.success("Plan Status Updated", service.setPlanActive(planKey, Boolean.TRUE.equals(body.get("active")))));
    }
    @PatchMapping("/global-admin/plans/{planKey}/configuration") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> configure(@PathVariable String planKey, @RequestBody Map<String,Object> body) {
        java.math.BigDecimal price = body.get("priceAmount") == null || body.get("priceAmount").toString().isBlank() ? null : new java.math.BigDecimal(body.get("priceAmount").toString());
        return ResponseEntity.ok(ApiResponse.success("Plan Configuration Saved", service.updatePlanConfiguration(planKey, (String) body.get("description"), price,
                (String) body.getOrDefault("currencyCode", "USD"), integer(body.get("durationDays"), 30), integer(body.get("trialDays"), 0),
                integerOrNull(body.get("employeeLimit")), body.get("storageLimit") == null ? null : body.get("storageLimit").toString())));
    }
    @PatchMapping("/global-admin/companies/{companyId}/subscription") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> assignCompanyPlan(@PathVariable Long companyId, @RequestBody Map<String,Object> body) {
        User actor = userService.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.success("Company Subscription Updated", service.assignCompanyPlan(companyId,
                (String) body.get("planKey"), (String) body.get("billingCycle"), Boolean.TRUE.equals(body.get("renew")), actor.getId(), actor.getFullName())));
    }
    @PatchMapping("/global-admin/companies/{companyId}/subscription/status") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> updateSubscriptionStatus(@PathVariable Long companyId, @RequestBody Map<String,Object> body) {
        User actor = userService.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.success("Subscription Status Updated", service.updateCompanySubscriptionStatus(companyId,
                (String) body.get("status"), actor.getId(), actor.getFullName())));
    }
    @PostMapping("/global-admin/companies/{companyId}/subscription/extend") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> extendSubscription(@PathVariable Long companyId, @RequestBody Map<String,Object> body) {
        User actor = userService.getCurrentUser();
        Integer days = body.get("days") == null ? null : Integer.valueOf(body.get("days").toString());
        return ResponseEntity.ok(ApiResponse.success("Subscription Term Extended", service.extendCompanySubscription(companyId, days,
                Boolean.TRUE.equals(body.get("trial")), actor.getId(), actor.getFullName())));
    }
    @GetMapping("/global-admin/plans/{planKey}/features") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> features(@PathVariable String planKey) { return ResponseEntity.ok(ApiResponse.success("Plan Features", service.planFeatures(planKey))); }
    @PutMapping("/global-admin/plans/{planKey}/features") @PreAuthorize("hasAuthority('GLOBAL_ADMIN')")
    public ResponseEntity<ApiResponse<?>> save(@PathVariable String planKey, @RequestBody Map<String,Boolean> config) { return ResponseEntity.ok(ApiResponse.success("Plan Features Saved", service.savePlanFeatures(planKey, config))); }

    @GetMapping("/entitlements")
    public ResponseEntity<ApiResponse<?>> entitlements(Authentication authentication) {
        User user = users.findByEmail(authentication.getName()).orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));
        if (user.getTenantCode() == null || user.getTenantCode().isBlank()) throw new IllegalArgumentException("No company is associated with this account");
        return ResponseEntity.ok(ApiResponse.success("Company Entitlements", service.companyEntitlements(user.getTenantCode())));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<?>> badRequest(IllegalArgumentException error) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(error.getMessage()));
    }

    private Integer integer(Object value, int fallback) { return value == null ? fallback : Integer.valueOf(value.toString()); }
    private Integer integerOrNull(Object value) { return value == null || value.toString().isBlank() ? null : Integer.valueOf(value.toString()); }
}
