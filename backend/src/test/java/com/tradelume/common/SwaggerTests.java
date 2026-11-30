package com.tradelume.common;

import java.math.BigDecimal;

import com.tradelume.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@ActiveProfiles("dev")
@AutoConfigureMockMvc
@AutoConfigureRestTestClient
@Import(SwaggerTests.DocumentedController.class)
class SwaggerTests extends IntegrationTest {

	@Autowired
	private RestTestClient client;

	@Test
	void describesVersionedPathsAndStringDecimals() {
		var body = this.client.get().uri("/v3/api-docs").exchange().expectStatus().isOk().expectBody();
		body.jsonPath("$.paths['/api/v1/documented']").exists();
		body.jsonPath("$.paths['/api/{version}/documented']").doesNotExist();
		body.jsonPath("$.paths['/api/v1/documented'].get.parameters").doesNotExist();
		body.jsonPath("$.paths['/api/v1/accounts'].get.parameters").doesNotExist();
		body.jsonPath("$.components.schemas.Documented.properties.price.type").isEqualTo("string");
	}

	@Test
	void servesSwaggerUi() {
		this.client.get().uri("/swagger-ui/index.html").exchange().expectStatus().isOk();
	}

	record Documented(BigDecimal price) {
	}

	@RestController
	@RequestMapping(path = "/documented", version = "1")
	static class DocumentedController {

		@GetMapping
		Documented get() {
			return new Documented(BigDecimal.ONE);
		}

	}

}
