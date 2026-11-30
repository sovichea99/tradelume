package com.goldtracker;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Base class for integration tests. Runs the full application against PostgreSQL in Testcontainers,
 * with all Flyway migrations applied. The context and container are shared between test classes,
 * so each test must create its own data or run in a rolled-back transaction.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
public abstract class IntegrationTest {
}
