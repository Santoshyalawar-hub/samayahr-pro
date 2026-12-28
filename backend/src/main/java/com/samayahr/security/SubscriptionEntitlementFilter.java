package com.samayahr.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.samayahr.entity.User;
import com.samayahr.repository.UserRepository;
import com.samayahr.service.FeatureRegistry;
import com.samayahr.service.SubscriptionFeatureService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Map;
import java.util.Comparator;

public class SubscriptionEntitlementFilter extends OncePerRequestFilter {
    private final SubscriptionFeatureService entitlements;
    private final UserRepository users;
    private final ObjectMapper mapper = new ObjectMapper();
    public SubscriptionEntitlementFilter(SubscriptionFeatureService entitlements, UserRepository users) { this.entitlements = entitlements; this.users = users; }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        FeatureRegistry.Definition feature = FeatureRegistry.FEATURES.stream()
            .filter(f -> f.apiPrefixes().stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/")))
            .max(Comparator.comparingInt(f -> f.apiPrefixes().stream()
                .filter(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"))
                .mapToInt(String::length).max().orElse(0))).orElse(null);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (feature == null || auth == null || !auth.isAuthenticated() || auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("GLOBAL_ADMIN") || a.getAuthority().equals("ROLE_GLOBAL_ADMIN"))) {
            chain.doFilter(request, response); return;
        }
        User user = users.findByEmail(auth.getName()).orElse(null);
        if (user == null || user.getTenantCode() == null || !entitlements.isEnabled(user.getTenantCode(), feature.key())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            mapper.writeValue(response.getOutputStream(), Map.of("success", false, "message", "This feature is not included in the active subscription plan", "feature", feature.key()));
            return;
        }
        chain.doFilter(request, response);
    }
}
