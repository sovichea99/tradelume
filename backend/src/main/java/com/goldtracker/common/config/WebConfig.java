package com.goldtracker.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves every application controller below {@code /api/v1}. Controllers map only their own path and
 * their version, e.g. {@code @RequestMapping(path = "/trades", version = "1")}.
 */
@Configuration(proxyBeanMethods = false)
class WebConfig implements WebMvcConfigurer {

	private static final String BASE_PACKAGE = "com.goldtracker";

	@Override
	public void configurePathMatch(PathMatchConfigurer configurer) {
		configurer.addPathPrefix("/api/v{version}",
				HandlerTypePredicate.forBasePackage(BASE_PACKAGE)
					.and(HandlerTypePredicate.forAnnotation(RestController.class)));
	}

	@Override
	public void configureApiVersioning(ApiVersionConfigurer configurer) {
		configurer.usePathSegment(1, (path) -> path.pathWithinApplication().value().startsWith("/api/"))
			.setVersionRequired(false)
			.addSupportedVersions("1");
	}

}
