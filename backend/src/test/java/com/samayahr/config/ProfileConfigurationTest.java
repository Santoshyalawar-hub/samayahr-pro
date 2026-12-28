package com.samayahr.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;

class ProfileConfigurationTest {
    @Test
    void localProfileResolvesRuntimeValuesWithoutConnectingToServices() {
        new ApplicationContextRunner()
                .withPropertyValues(
                        "spring.profiles.active=local",
                        "DB_URL=jdbc:mysql://localhost:3306/samayahr_test_only",
                        "DB_USERNAME=unit-test-user",
                        "APP_BASE_URL=http://frontend.test",
                        "APP_API_BASE_URL=http://backend.test",
                        "CORS_ALLOWED_ORIGINS=http://frontend.test",
                        "FILE_UPLOAD_DIR=./target/test-uploads")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    assertEquals("local", context.getEnvironment().getActiveProfiles()[0]);
                    assertEquals("jdbc:mysql://localhost:3306/samayahr_test_only", context.getEnvironment().getProperty("spring.datasource.url"));
                    assertEquals("http://frontend.test", context.getEnvironment().getProperty("app.base-url"));
                });
    }

    @Test
    void productionProfileUsesDeploymentEnvironmentAndDoesNotImportLocalEnvFile() {
        new ApplicationContextRunner()
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "DB_URL=jdbc:mysql://deployment-db.invalid:3306/samayadb",
                        "DB_USERNAME=deployment-user",
                        "DB_PASSWORD=deployment-password",
                        "APP_BASE_URL=https://frontend.example.test",
                        "APP_API_BASE_URL=https://backend.example.test",
                        "APP_GOOGLE_REDIRECT_URI=https://backend.example.test/api/email/oauth/google/callback",
                        "CORS_ALLOWED_ORIGINS=https://frontend.example.test",
                        "FILE_UPLOAD_DIR=/srv/samayahr/uploads")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    assertEquals("jdbc:mysql://deployment-db.invalid:3306/samayadb", context.getEnvironment().getProperty("spring.datasource.url"));
                    assertEquals("deployment-user", context.getEnvironment().getProperty("spring.datasource.username"));
                    assertEquals("https://frontend.example.test", context.getEnvironment().getProperty("app.base-url"));
                });
    }
}
