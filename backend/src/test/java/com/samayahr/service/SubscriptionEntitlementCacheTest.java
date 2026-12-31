package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.samayahr.repository.ApplicationFeatureRepository;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.PlanFeatureRepository;
import com.samayahr.repository.SubscriptionPlanRepository;
import com.samayahr.entity.Company;

class SubscriptionEntitlementCacheTest {

    @SuppressWarnings("unchecked")
    @Test
    void cachedEntitlementsStayScopedToTheRequestedTenant() {
        SubscriptionPlanRepository plans = mock(SubscriptionPlanRepository.class);
        ApplicationFeatureRepository features = mock(ApplicationFeatureRepository.class);
        PlanFeatureRepository grants = mock(PlanFeatureRepository.class);
        CompanyRepository companies = mock(CompanyRepository.class);
        RedisEntitlementCache cache = mock(RedisEntitlementCache.class);
        SubscriptionFeatureService service = new SubscriptionFeatureService(
                plans, features, grants, companies, cache, mock(ActivityLogService.class));

        when(cache.get("NORTH-01")).thenReturn(Optional.of(new CompanyEntitlementSnapshot(
                "Basic", true, Map.of("ATTENDANCE", true))));
        when(cache.get("SOUTH-02")).thenReturn(Optional.of(new CompanyEntitlementSnapshot(
                "Starter", false, Map.of("PAYROLL", false))));

        Map<String, Object> north = service.companyEntitlements("NORTH-01");
        Map<String, Object> south = service.companyEntitlements("SOUTH-02");

        assertEquals("Basic", north.get("plan"));
        assertEquals(Map.of("ATTENDANCE", true), north.get("features"));
        assertEquals("Starter", south.get("plan"));
        assertEquals(Map.of("PAYROLL", false), south.get("features"));
        verify(cache).get("NORTH-01");
        verify(cache).get("SOUTH-02");
        verifyNoInteractions(plans, features, grants, companies);
    }

    @Test
    void cacheMissFallsBackToCompanyAndPlanRepositories() {
        SubscriptionPlanRepository plans = mock(SubscriptionPlanRepository.class);
        ApplicationFeatureRepository features = mock(ApplicationFeatureRepository.class);
        PlanFeatureRepository grants = mock(PlanFeatureRepository.class);
        CompanyRepository companies = mock(CompanyRepository.class);
        RedisEntitlementCache cache = mock(RedisEntitlementCache.class);
        SubscriptionFeatureService service = new SubscriptionFeatureService(
                plans, features, grants, companies, cache, mock(ActivityLogService.class));
        Company company = new Company();
        company.setTenantCode("NORTH-01");
        company.setPlan("Basic");
        company.setStatus("ACTIVE");
        when(cache.get("NORTH-01")).thenReturn(Optional.empty());
        when(companies.findByTenantCode("NORTH-01")).thenReturn(Optional.of(company));
        when(plans.findByPlanKeyIgnoreCase("BASIC")).thenReturn(Optional.empty());

        Map<String, Object> result = service.companyEntitlements("NORTH-01");

        assertEquals("Basic", result.get("plan"));
        assertEquals(true, result.get("active"));
        assertEquals(Map.of(), result.get("features"));
        verify(companies).findByTenantCode("NORTH-01");
        verify(cache).put("NORTH-01", new CompanyEntitlementSnapshot(
                "Basic", true, Map.of()));
    }
}
