package com.tradelume;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs V2 on V1 data, in a schema of its own. */
class AccountKindsMigrationTests extends IntegrationTest {

	private static final String SCHEMA = "migration_test";

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void keepsV1AccountsAsPersonalAccounts() {
		flyway().target("1").load().migrate();
		this.jdbc.sql("INSERT INTO migration_test.users (email, password_hash, display_name) VALUES ('a@example.com', 'x', 'A')")
			.update();
		this.jdbc.sql("""
				INSERT INTO migration_test.accounts (user_id, name, type, start_balance)
				SELECT id, v.type, v.type, 123.45 FROM migration_test.users, (VALUES ('LIVE'), ('DEMO'), ('DEMO')) v(type)
				""").update();

		flyway().load().migrate();

		assertThat(this.jdbc.sql("""
				SELECT count(*) FROM migration_test.accounts
				WHERE type = 'PERSONAL' AND currency = 'USD' AND leverage IS NULL AND start_balance = 123.45
				""").query(Long.class).single()).isEqualTo(3);
	}

	private FluentConfiguration flyway() {
		return Flyway.configure().dataSource(this.dataSource).schemas(SCHEMA).defaultSchema(SCHEMA);
	}

}
