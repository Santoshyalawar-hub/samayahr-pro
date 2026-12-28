package com.samayahr.service;

import java.util.LinkedHashMap;
import java.util.Map;

/** Small cache payload containing plan entitlements only; it has no employee data. */
public record CompanyEntitlementSnapshot(String plan, boolean active,
                                         Map<String, Boolean> features) {
    public Map<String, Object> toResponse() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("plan", plan);
        result.put("active", active);
        result.put("features", new LinkedHashMap<>(features));
        return result;
    }
}
