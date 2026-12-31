package com.samayahr.service;

import com.samayahr.entity.*;
import com.samayahr.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SubscriptionFeatureService implements CommandLineRunner {
    private final SubscriptionPlanRepository plans;
    private final ApplicationFeatureRepository features;
    private final PlanFeatureRepository grants;
    private final CompanyRepository companies;
    private final RedisEntitlementCache entitlementCache;
    private final ActivityLogService activityLogs;

    public SubscriptionFeatureService(SubscriptionPlanRepository plans, ApplicationFeatureRepository features,
            PlanFeatureRepository grants, CompanyRepository companies, RedisEntitlementCache entitlementCache,
            ActivityLogService activityLogs) {
        this.plans = plans; this.features = features; this.grants = grants; this.companies = companies;
        this.entitlementCache = entitlementCache; this.activityLogs = activityLogs;
    }

    private static String key(String value) {
        return value == null ? "BASIC" : value.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
    }

    @Override @Transactional
    public void run(String... args) {
        Set<String> planNames = new LinkedHashSet<>(List.of("Starter", "Basic", "Professional", "Enterprise"));
        companies.findAll().stream().map(Company::getPlan).filter(Objects::nonNull).filter(s -> !s.isBlank()).forEach(planNames::add);
        boolean firstCatalogSetup = plans.count() == 0;
        for (String name : planNames) {
            String planKey = key(name);
            SubscriptionPlan plan = plans.findByPlanKeyIgnoreCase(planKey).orElseGet(() -> {
                SubscriptionPlan p = new SubscriptionPlan(); p.setPlanKey(planKey); p.setName(name.trim()); return plans.save(p);
            });
            for (FeatureRegistry.Definition def : FeatureRegistry.FEATURES) {
                ApplicationFeature feature = features.findByFeatureKey(def.key()).orElseGet(() -> {
                    ApplicationFeature f = new ApplicationFeature(); f.setFeatureKey(def.key()); f.setName(def.name()); f.setDescription(def.description()); f.setCategory(def.category()); return features.save(f);
                });
                if (grants.findByPlanIdAndFeatureId(plan.getId(), feature.getId()).isEmpty()) {
                    PlanFeature grant = new PlanFeature(); grant.setPlan(plan); grant.setFeature(feature);
                    // Preserve the currently running app on first upgrade. Future registry additions are off.
                    grant.setEnabled(firstCatalogSetup); grants.save(grant);
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> listPlans() {
        return plans.findAll().stream().map(p -> {
            List<PlanFeature> rows = grants.findByPlanId(p.getId()); long enabled = rows.stream().filter(PlanFeature::isEnabled).count();
            Map<String,Object> m = new LinkedHashMap<>(); m.put("id",p.getId()); m.put("key",p.getPlanKey()); m.put("name",p.getName()); m.put("active",p.isActive()); m.put("enabledCount",enabled); m.put("availableCount",features.count());
            m.put("description",p.getDescription()); m.put("priceAmount",p.getPriceAmount()); m.put("currencyCode",p.getCurrencyCode()); m.put("durationDays",p.getDurationDays()); m.put("trialDays",p.getTrialDays()); m.put("employeeLimit",p.getEmployeeLimit()); m.put("storageLimit",p.getStorageLimit()); return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> planFeatures(String planKey) {
        SubscriptionPlan plan = plans.findByPlanKeyIgnoreCase(key(planKey)).orElseThrow(() -> new IllegalArgumentException("Subscription plan not found"));
        Map<Long,Boolean> enabled = grants.findByPlanId(plan.getId()).stream().collect(Collectors.toMap(x -> x.getFeature().getId(), PlanFeature::isEnabled));
        return features.findAll().stream().filter(ApplicationFeature::isActive).map(f -> {
            Map<String,Object> m = new LinkedHashMap<>(); m.put("key",f.getFeatureKey()); m.put("name",f.getName()); m.put("description",f.getDescription()); m.put("category",f.getCategory()); m.put("enabled",enabled.getOrDefault(f.getId(),false)); return m;
        }).toList();
    }

    @Transactional
    public List<Map<String,Object>> savePlanFeatures(String planKey, Map<String,Boolean> config) {
        SubscriptionPlan plan = plans.findByPlanKeyIgnoreCase(key(planKey)).orElseThrow(() -> new IllegalArgumentException("Subscription plan not found"));
        for (ApplicationFeature feature : features.findAll()) {
            PlanFeature grant = grants.findByPlanIdAndFeatureId(plan.getId(), feature.getId()).orElseGet(() -> { PlanFeature x = new PlanFeature(); x.setPlan(plan); x.setFeature(feature); return x; });
            grant.setEnabled(Boolean.TRUE.equals(config.get(feature.getFeatureKey()))); grants.save(grant);
        }
        entitlementCache.evictAllAfterCommit();
        return planFeatures(planKey);
    }

    @Transactional
    public Map<String,Object> createPlan(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Plan name is required");
        String planKey = key(name);
        if (plans.findByPlanKeyIgnoreCase(planKey).isPresent()) throw new IllegalArgumentException("Plan already exists");
        SubscriptionPlan p = new SubscriptionPlan(); p.setPlanKey(planKey); p.setName(name.trim()); plans.save(p);
        // New plans start with every capability disabled.
        for (ApplicationFeature f : features.findAll()) { PlanFeature g = new PlanFeature(); g.setPlan(p); g.setFeature(f); g.setEnabled(false); grants.save(g); }
        entitlementCache.evictAllAfterCommit();
        return Map.of("key",p.getPlanKey(),"name",p.getName(),"active",p.isActive());
    }

    @Transactional
    public Map<String,Object> setPlanActive(String planKey, boolean active) {
        SubscriptionPlan plan = plans.findByPlanKeyIgnoreCase(key(planKey))
                .orElseThrow(() -> new IllegalArgumentException("Subscription plan not found"));
        plan.setActive(active);
        plans.save(plan);
        entitlementCache.evictAllAfterCommit();
        return Map.of("key", plan.getPlanKey(), "name", plan.getName(), "active", plan.isActive());
    }

    @Transactional
    public Map<String,Object> updatePlanConfiguration(String planKey, String description, BigDecimal priceAmount, String currencyCode,
            Integer durationDays, Integer trialDays, Integer employeeLimit, String storageLimit) {
        SubscriptionPlan plan = plans.findByPlanKeyIgnoreCase(key(planKey))
                .orElseThrow(() -> new IllegalArgumentException("Subscription plan not found"));
        if (priceAmount != null && priceAmount.signum() < 0) throw new IllegalArgumentException("Plan price cannot be negative");
        String currency = currencyCode == null ? "USD" : currencyCode.trim().toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) throw new IllegalArgumentException("Currency must be a 3-letter ISO code");
        if (durationDays == null || durationDays < 1 || durationDays > 3650) throw new IllegalArgumentException("Plan duration must be between 1 and 3650 days");
        if (trialDays == null || trialDays < 0 || trialDays > durationDays) throw new IllegalArgumentException("Trial days must be between 0 and the plan duration");
        if (employeeLimit != null && employeeLimit < 1) throw new IllegalArgumentException("Employee limit must be positive or empty");
        if (storageLimit != null && storageLimit.length() > 40) throw new IllegalArgumentException("Storage limit is too long");
        if (description != null && description.length() > 500) throw new IllegalArgumentException("Plan description must be 500 characters or fewer");
        plan.setDescription(description == null || description.isBlank() ? null : description.trim());
        plan.setPriceAmount(priceAmount); plan.setCurrencyCode(currency); plan.setDurationDays(durationDays);
        plan.setTrialDays(trialDays); plan.setEmployeeLimit(employeeLimit); plan.setStorageLimit(storageLimit == null || storageLimit.isBlank() ? null : storageLimit.trim());
        plans.save(plan);
        return listPlans().stream().filter(row -> plan.getPlanKey().equals(row.get("key"))).findFirst().orElseThrow();
    }

    @Transactional
    public Map<String,Object> assignCompanyPlan(Long companyId, String planKey, String billingCycle, boolean renew,
            Long actorId, String actorName) {
        Company company = companies.findById(companyId).orElseThrow(() -> new IllegalArgumentException("Company not found"));
        SubscriptionPlan plan = plans.findByPlanKeyIgnoreCase(key(planKey)).orElseThrow(() -> new IllegalArgumentException("Subscription plan not found"));
        if (!plan.isActive()) throw new IllegalArgumentException("Activate this plan before assigning it to a company");
        String cycle = billingCycle == null ? "MONTHLY" : billingCycle.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("MONTHLY", "QUARTERLY", "YEARLY", "CUSTOM").contains(cycle)) throw new IllegalArgumentException("Unsupported billing cycle");
        LocalDate today = LocalDate.now();
        LocalDate start = renew && company.getExpiryDate() != null && !company.getExpiryDate().isBefore(today) ? company.getExpiryDate().plusDays(1) : today;
        int days = switch (cycle) { case "MONTHLY" -> 30; case "QUARTERLY" -> 90; case "YEARLY" -> 365; default -> plan.getDurationDays() == null ? 30 : plan.getDurationDays(); };
        int trial = renew ? 0 : Math.min(plan.getTrialDays() == null ? 0 : plan.getTrialDays(), days);
        company.setPlan(plan.getName()); company.setBillingCycle(cycle); company.setStartDate(start);
        company.setExpiryDate(start.plusDays(trial > 0 ? trial : days).minusDays(1));
        company.setSubscriptionStatus(trial > 0 ? "TRIAL" : "ACTIVE");
        company.setRenewalStatus(renew ? "RENEWED" : "ASSIGNED");
        if (plan.getEmployeeLimit() != null) company.setEmployeeLimit(plan.getEmployeeLimit());
        if (plan.getStorageLimit() != null) company.setStorageLimit(plan.getStorageLimit());
        companies.save(company);
        entitlementCache.evictTenantAfterCommit(company.getTenantCode());
        activityLogs.log(renew ? "SUBSCRIPTION_RENEWED" : "SUBSCRIPTION_PLAN_ASSIGNED",
                (renew ? "Subscription renewed" : "Subscription plan assigned") + " for " + company.getDisplayName() + " (" + plan.getName() + ")",
                "success", "Subscription", company.getId(), company.getTenantCode(), actorId, actorName);
        return Map.of("companyId", company.getId(), "plan", company.getPlan(), "billingCycle", cycle,
                "startDate", company.getStartDate(), "expiryDate", company.getExpiryDate(),
                "subscriptionStatus", company.getSubscriptionStatus(), "renewalStatus", company.getRenewalStatus());
    }

    @Transactional
    public Map<String,Object> updateCompanySubscriptionStatus(Long companyId, String status, Long actorId, String actorName) {
        Company company = companies.findById(companyId).orElseThrow(() -> new IllegalArgumentException("Company not found"));
        String next = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("TRIAL", "ACTIVE", "PAST_DUE", "EXPIRED", "SUSPENDED", "CANCELLED").contains(next)) throw new IllegalArgumentException("Unsupported subscription status");
        String previous = company.getSubscriptionStatus();
        company.setSubscriptionStatus(next);
        companies.save(company);
        entitlementCache.evictTenantAfterCommit(company.getTenantCode());
        activityLogs.log("SUBSCRIPTION_STATUS_CHANGED", "Subscription status changed from " + previous + " to " + next + " for " + company.getDisplayName(),
                "warning", "Subscription", company.getId(), company.getTenantCode(), actorId, actorName);
        return Map.of("companyId", company.getId(), "subscriptionStatus", company.getSubscriptionStatus(), "companyStatus", company.getStatus() == null ? "" : company.getStatus());
    }

    @Transactional
    public Map<String,Object> extendCompanySubscription(Long companyId, Integer days, boolean trial, Long actorId, String actorName) {
        Company company = companies.findById(companyId).orElseThrow(() -> new IllegalArgumentException("Company not found"));
        if (days == null || days < 1 || days > 3650) throw new IllegalArgumentException("Extension must be between 1 and 3650 days");
        if (trial && !"TRIAL".equalsIgnoreCase(company.getSubscriptionStatus())) throw new IllegalArgumentException("Only a trial subscription can receive a trial extension");
        LocalDate today = LocalDate.now();
        LocalDate base = company.getExpiryDate() == null || company.getExpiryDate().isBefore(today) ? today : company.getExpiryDate();
        company.setExpiryDate(base.plusDays(days));
        if (trial) company.setSubscriptionStatus("TRIAL");
        companies.save(company);
        entitlementCache.evictTenantAfterCommit(company.getTenantCode());
        activityLogs.log(trial ? "SUBSCRIPTION_TRIAL_EXTENDED" : "SUBSCRIPTION_EXTENDED",
                (trial ? "Trial" : "Subscription") + " extended by " + days + " days for " + company.getDisplayName(),
                "success", "Subscription", company.getId(), company.getTenantCode(), actorId, actorName);
        return Map.of("companyId", company.getId(), "expiryDate", company.getExpiryDate(), "subscriptionStatus", company.getSubscriptionStatus());
    }

    @Transactional(readOnly = true)
    public Map<String,Object> companyEntitlements(String tenantCode) {
        Optional<CompanyEntitlementSnapshot> cached = entitlementCache.get(tenantCode);
        if (cached.isPresent()) return cached.get().toResponse();

        Company company = companies.findByTenantCode(tenantCode).orElseThrow(() -> new IllegalArgumentException("Company not found"));
        boolean valid = company.getStatus() == null || company.getStatus().equalsIgnoreCase("ACTIVE");
        valid = valid && (company.getStartDate() == null || !company.getStartDate().isAfter(LocalDate.now()));
        String planKey = key(company.getPlan());
        Map<String,Boolean> enabled = new LinkedHashMap<>();
        if (valid) plans.findByPlanKeyIgnoreCase(planKey).ifPresent(p -> grants.findByPlanId(p.getId()).forEach(g -> enabled.put(g.getFeature().getFeatureKey(), g.isEnabled())));
        CompanyEntitlementSnapshot snapshot = new CompanyEntitlementSnapshot(company.getPlan(), valid, enabled);
        entitlementCache.put(tenantCode, snapshot);
        return snapshot.toResponse();
    }

    @Transactional(readOnly = true)
    public boolean isEnabled(String tenantCode, String featureKey) {
        Map<String,Object> entitlement = companyEntitlements(tenantCode);
        if (!Boolean.TRUE.equals(entitlement.get("active"))) return false;
        Object map = entitlement.get("features");
        return map instanceof Map<?,?> m && Boolean.TRUE.equals(m.get(featureKey));
    }
}
