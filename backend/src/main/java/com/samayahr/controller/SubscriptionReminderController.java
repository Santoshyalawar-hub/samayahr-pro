package com.samayahr.controller;

import com.samayahr.repository.CompanyRepository;
import com.samayahr.service.SaasEmailCommunicationService;
import com.samayahr.service.SubscriptionReminderService;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubscriptionReminderController {
    private final SubscriptionReminderService reminders;
    private final CompanyRepository companies;
    private final SaasEmailCommunicationService communications;
    public SubscriptionReminderController(SubscriptionReminderService reminders, CompanyRepository companies, SaasEmailCommunicationService communications) {
        this.reminders = reminders; this.companies = companies; this.communications = communications;
    }
    @GetMapping("/api/subscription/me")
    public Map<String, Object> mine(Authentication auth) { return Map.of("success", true, "data", reminders.forTenant(auth.getName())); }
    @GetMapping("/api/global-admin/companies/{id}/communications")
    public ResponseEntity<?> companyHistory(@PathVariable Long id) {
        return companies.findById(id).<ResponseEntity<?>>map(c -> ResponseEntity.ok(Map.of("success", true, "data", communications.history(c.getId()))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
    @GetMapping("/api/global-admin/communications")
    public Map<String, Object> latestHistory() { return Map.of("success", true, "data", communications.latestHistory()); }
}
