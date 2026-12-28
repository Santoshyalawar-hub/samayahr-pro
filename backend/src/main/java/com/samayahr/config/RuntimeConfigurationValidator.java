package com.samayahr.config;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Fails startup with property names (never values) when essential runtime config is missing. */
@Component
@Profile({"local", "prod"})
public class RuntimeConfigurationValidator implements EnvironmentAware {
    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @jakarta.annotation.PostConstruct
    public void validate() {
        List<String> missing = new ArrayList<>();
        require("spring.datasource.url", missing);
        require("spring.datasource.username", missing);
        require("jwt.secret", missing);
        require("global.admin.secret", missing);
        require("app.base-url", missing);
        require("app.api-base-url", missing);
        require("cors.allowed-origins", missing);
        require("file.upload-dir", missing);
        if (environment.acceptsProfiles(org.springframework.core.env.Profiles.of("prod"))) {
            require("cloudinary.cloud-name", missing);
            require("cloudinary.api-key", missing);
            require("cloudinary.api-secret", missing);
        }

        String jwtSecret = environment.getProperty("jwt.secret", "");
        if (jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 UTF-8 bytes. Configure it in backend/.env.local for local development or in the hosting secret manager for production.");
        }
        validateUrl("app.base-url", missing);
        validateUrl("app.api-base-url", missing);

        if (!missing.isEmpty()) {
            String profile = environment.acceptsProfiles(org.springframework.core.env.Profiles.of("prod")) ? "production hosting environment" : "backend/.env.local";
            throw new IllegalStateException("Required SamayaHR configuration is missing or invalid: " + String.join(", ", missing)
                    + ". Set these values in " + profile + ". Secret values are intentionally not printed.");
        }
    }

    private void require(String key, List<String> missing) {
        if (!StringUtils.hasText(environment.getProperty(key))) missing.add(key);
    }

    private void validateUrl(String key, List<String> missing) {
        String value = environment.getProperty(key);
        if (!StringUtils.hasText(value)) return;
        try {
            URI uri = URI.create(value);
            if (uri.getHost() == null || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) missing.add(key + " (must be an HTTP(S) URL)");
        } catch (IllegalArgumentException exception) {
            missing.add(key + " (must be an HTTP(S) URL)");
        }
    }
}
