package com.samayahr.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class RuntimeConfigurationValidatorTest {
    @Test
    void acceptsCompleteConfiguration() {
        RuntimeConfigurationValidator validator = new RuntimeConfigurationValidator();
        validator.setEnvironment(validEnvironment());
        assertDoesNotThrow(validator::validate);
    }

    @Test
    void reportsMissingPropertyNamesWithoutPrintingSecrets() {
        MockEnvironment environment = validEnvironment();
        environment.setProperty("global.admin.secret", "a-secret-that-must-not-appear-in-errors");
        environment.setProperty("spring.datasource.url", "");
        RuntimeConfigurationValidator validator = new RuntimeConfigurationValidator();
        validator.setEnvironment(environment);

        IllegalStateException error = assertThrows(IllegalStateException.class, validator::validate);
        assertFalse(error.getMessage().contains("a-secret-that-must-not-appear-in-errors"));
        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("spring.datasource.url"));
    }

    @Test
    void rejectsShortJwtSecretsWithoutEchoingThem() {
        MockEnvironment environment = validEnvironment();
        environment.setProperty("jwt.secret", "too-short-secret-value");
        RuntimeConfigurationValidator validator = new RuntimeConfigurationValidator();
        validator.setEnvironment(environment);

        IllegalStateException error = assertThrows(IllegalStateException.class, validator::validate);
        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("JWT_SECRET"));
        assertFalse(error.getMessage().contains("too-short-secret-value"));
    }

    @Test
    void requiresCloudinaryCredentialsInProductionProfile() {
        MockEnvironment environment = validEnvironment();
        environment.setActiveProfiles("prod");
        environment.setProperty("cloudinary.api-secret", "api-secret-value");
        RuntimeConfigurationValidator validator = new RuntimeConfigurationValidator();
        validator.setEnvironment(environment);

        IllegalStateException error = assertThrows(IllegalStateException.class, validator::validate);
        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("cloudinary.cloud-name"));
        assertFalse(error.getMessage().contains("api-secret-value"));
    }

    private MockEnvironment validEnvironment() {
        return new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:mysql://localhost:3306/samayadb")
                .withProperty("spring.datasource.username", "root")
                .withProperty("jwt.secret", "01234567890123456789012345678901")
                .withProperty("global.admin.secret", "test-only-global-admin-secret")
                .withProperty("app.base-url", "http://localhost:5173")
                .withProperty("app.api-base-url", "http://localhost:8080")
                .withProperty("cors.allowed-origins", "http://localhost:5173")
                .withProperty("file.upload-dir", "./uploads");
    }
}
