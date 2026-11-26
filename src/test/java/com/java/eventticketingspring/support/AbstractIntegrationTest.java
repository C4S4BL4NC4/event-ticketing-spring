package com.java.eventticketingspring.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base class for integration tests: real PostgreSQL via Testcontainers,
 * schema created by the real Flyway migrations (no H2, no ddl-auto).
 */
@SpringBootTest
@Testcontainers
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    static {
        // Shared container for the whole test JVM (faster than one per class).
        postgres.start();
    }
}
