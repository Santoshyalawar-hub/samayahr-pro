package com.samayahr.service;

import com.samayahr.entity.*;
import com.samayahr.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SubscriptionFeatureService implements CommandLineRunner {
    private final SubscriptionPlanRepository plans;
    private final ApplicationFeatureRepository features;
    private final PlanFeatureRepository grants;
    private final CompanyRepository companies;
    private final RedisEntitlementCache entitlementCache;

    public SubscriptionFeatureService(SubscriptionPlanRepository plans, ApplicationFeatureRepository features,
            PlanFeatureRepository grants, CompanyRepository companies, RedisEntitlementCache entitlementCache) {
        this.plans = plans; this.features = features; this.grants = grants; this.companies = companies;
        this.entitlementCache = entitlementCache;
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
            Map<String,Object> m = new LinkedHashMap<>(); m.put("id",p.getId()); m.put("key",p.getPlanKey()); m.put("name",p.getName()); m.put("active",p.isActive()); m.put("enabledCount",enabled); m.put("availableCount",features.count()); return m;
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
