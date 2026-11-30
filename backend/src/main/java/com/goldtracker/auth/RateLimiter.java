package com.goldtracker.auth;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

/** Limits requests per client IP, in memory. Several backend instances would need a shared store. */
class RateLimiter {

	private static final int IPV6_PREFIX_BYTES = 8;

	private final AuthProperties.Limit limit;

	private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

	RateLimiter(AuthProperties.Limit limit) {
		this.limit = limit;
	}

	/** Returns the time to wait if the client has used up its requests. */
	Optional<Duration> tryAcquire(String ip) {
		ConsumptionProbe probe = this.buckets.computeIfAbsent(key(ip), (key) -> newBucket())
			.tryConsumeAndReturnRemaining(1);
		return probe.isConsumed() ? Optional.empty()
				: Optional.of(Duration.ofNanos(probe.getNanosToWaitForRefill()));
	}

	/** Removes full buckets. They are equivalent to new ones. */
	void purge() {
		this.buckets.values().removeIf((bucket) -> bucket.getAvailableTokens() >= this.limit.requests());
	}

	int size() {
		return this.buckets.size();
	}

	private Bucket newBucket() {
		return Bucket.builder()
			.addLimit((bandwidth) -> bandwidth.capacity(this.limit.requests())
				.refillGreedy(this.limit.requests(), this.limit.period()))
			.build();
	}

	/** One client usually controls a whole IPv6 /64 network, so that counts as one client. */
	private static String key(String ip) {
		if (!ip.contains(":")) {
			return ip;
		}
		try {
			byte[] address = InetAddress.getByName(ip).getAddress();
			return (address.length == 16) ? HexFormat.of().formatHex(Arrays.copyOf(address, IPV6_PREFIX_BYTES)) : ip;
		}
		catch (UnknownHostException ex) {
			return ip;
		}
	}

}
