package com.samayahr.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.samayahr.service.PlatformMaintenanceService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class MaintenanceModeFilter extends OncePerRequestFilter {
    private final PlatformMaintenanceService maintenance;
    private final ObjectMapper mapper = new ObjectMapper();

    public MaintenanceModeFilter(PlatformMaintenanceService maintenance) { this.maintenance = maintenance; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (request.getMethod().equalsIgnoreCase("OPTIONS") || path.equals("/api/platform/maintenance/status") || path.equals("/api/auth/logout")) {
            chain.doFilter(request, response);
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean globalAdmin = auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("GLOBAL_ADMIN") || a.getAuthority().equals("ROLE_GLOBAL_ADMIN"));
        if (!globalAdmin && maintenance.current().isEnabled()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setHeader("Retry-After", "300");
            response.setContentType("application/json");
            mapper.writeValue(response.getOutputStream(), Map.of(
                    "success", false,
                    "code", "MAINTENANCE_MODE",
                    "message", maintenance.current().getMessage()));
            return;
        }
        chain.doFilter(request, response);
    }
}
