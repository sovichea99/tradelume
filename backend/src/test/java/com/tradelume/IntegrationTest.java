package com.tradelume;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * Base class for integration tests. Runs the full application against PostgreSQL in Testcontainers,
 * with all Flyway migrations applied. The context and container are shared between test classes,
 * so each test must create its own data or run in a rolled-back transaction.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@TestPropertySource(properties = { "app.auth.jwt-secret=test-secret-with-at-least-32-bytes-0123456789",
		"app.uploads.dir=target/test-uploads",
		// Tests share one client IP
		"app.auth.rate-limits.login.requests=100000", "app.auth.rate-limits.register.requests=100000",
		"app.auth.rate-limits.refresh.requests=100000" })
public abstract class IntegrationTest {
}
