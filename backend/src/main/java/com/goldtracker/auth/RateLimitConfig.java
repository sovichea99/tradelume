package com.goldtracker.auth;

import java.time.Duration;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class RateLimitConfig implements WebMvcConfigurer {

	private final RateLimiter login;

	private final RateLimiter register;

	private final RateLimiter refresh;

	RateLimitConfig(AuthProperties properties) {
		this.login = new RateLimiter(properties.rateLimits().login());
		this.register = new RateLimiter(properties.rateLimits().register());
		this.refresh = new RateLimiter(properties.rateLimits().refresh());
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new Interceptor(this.login)).addPathPatterns("/api/*/auth/login");
		registry.addInterceptor(new Interceptor(this.register)).addPathPatterns("/api/*/auth/register");
		registry.addInterceptor(new Interceptor(this.refresh)).addPathPatterns("/api/*/auth/refresh");
	}

	@Scheduled(fixedDelayString = "PT10M")
	void purge() {
		List.of(this.login, this.register, this.refresh).forEach(RateLimiter::purge);
	}

	private record Interceptor(RateLimiter limiter) implements HandlerInterceptor {

		@Override
		public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
			this.limiter.tryAcquire(request.getRemoteAddr()).ifPresent(Interceptor::reject);
			return true;
		}

		private static void reject(Duration wait) {
			ErrorResponseException ex = new ErrorResponseException(HttpStatus.TOO_MANY_REQUESTS, ProblemDetail
				.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Try again later."), null);
			ex.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(wait.plusMillis(999).toSeconds()));
			throw ex;
		}

	}

}
