package com.goldtracker.auth;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTests {

	private final RateLimiter limiter = new RateLimiter(new AuthProperties.Limit(1, Duration.ofHours(1)));

	@Test
	void countsEachIpv4AddressSeparately() {
		assertThat(this.limiter.tryAcquire("192.0.2.1")).isEmpty();
		assertThat(this.limiter.tryAcquire("192.0.2.2")).isEmpty();
		assertThat(this.limiter.tryAcquire("192.0.2.1")).hasValueSatisfying(
				(wait) -> assertThat(wait).isBetween(Duration.ofMinutes(59), Duration.ofHours(1)));
	}

	@Test
	void countsAnIpv6NetworkAsOneClient() {
		assertThat(this.limiter.tryAcquire("2001:db8:0:1::1")).isEmpty();
		assertThat(this.limiter.tryAcquire("2001:db8:0:1:ffff::2")).isPresent();
		assertThat(this.limiter.tryAcquire("2001:db8:0:2::1")).isEmpty();
	}

	@Test
	void purgeKeepsOnlyClientsWithUsedRequests() throws InterruptedException {
		RateLimiter fast = new RateLimiter(new AuthProperties.Limit(1, Duration.ofMillis(50)));
		fast.tryAcquire("192.0.2.1");
		this.limiter.tryAcquire("192.0.2.1");
		Thread.sleep(100);

		fast.purge();
		this.limiter.purge();

		assertThat(fast.size()).isZero();
		assertThat(this.limiter.size()).isOne();
	}

}
