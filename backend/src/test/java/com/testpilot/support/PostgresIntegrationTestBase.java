package com.testpilot.support;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Shared PostgreSQL integration test base.
 * Uses Testcontainers {@code postgres:16-alpine} by default, or an external local PostgreSQL instance
 * when {@code -Dtest.use.local.pg=true} (configured via TEST_DB_URL / TEST_DB_USERNAME / TEST_DB_PASSWORD).
 */
@ActiveProfiles("test")
public abstract class PostgresIntegrationTestBase {

    private static final boolean USE_LOCAL_PG = Boolean.getBoolean("test.use.local.pg");
    private static final PostgreSQLContainer<?> POSTGRES;

    static {
        if (USE_LOCAL_PG) {
            POSTGRES = null;
        } else {
            POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("testpilot_test")
                    .withUsername("testpilot")
                    .withPassword("testpilot");
            POSTGRES.start();
        }
    }

    @DynamicPropertySource
    static void registerDataSourceProperties(DynamicPropertyRegistry registry) {
        if (USE_LOCAL_PG) {
            registry.add("spring.datasource.url", () -> envOrDefault("TEST_DB_URL", "jdbc:postgresql://localhost:5432/testpilot_test"));
            registry.add("spring.datasource.username", () -> envOrDefault("TEST_DB_USERNAME", "testpilot"));
            registry.add("spring.datasource.password", () -> envOrDefault("TEST_DB_PASSWORD", "testpilot"));
        } else {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        }
    }

    private static String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
