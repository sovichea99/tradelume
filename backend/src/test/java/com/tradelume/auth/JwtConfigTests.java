package com.tradelume.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class JwtConfigTests {

	@Test
	void rejectsShortSecretWithoutPrintingIt() {
		AuthProperties properties = new AuthProperties("short-secret", null, null, true, true, null);

		assertThatIllegalStateException().isThrownBy(() -> JwtConfig.key(properties))
			.withMessageContaining("JWT_SECRET")
			.withMessageNotContaining("short-secret");
	}

}
