package com.java.eventticketingspring.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base class for integration tests: real PostgreSQL via Testcontainers,
 * schema created by the real Flyway migrations (no H2, no ddl-auto).
 *
 * The background hold sweeper is off by default so tests stay deterministic;
 * tests that need it enable it explicitly.
 */
@SpringBootTest(properties = "app.holds.sweeper.enabled=false")
@AutoConfigureMockMvc
@Testcontainers
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    static {
        // Shared container for the whole test JVM (faster than one per class).
        postgres.start();
    }

    @Autowired
    protected MockMvc mvc;
}
