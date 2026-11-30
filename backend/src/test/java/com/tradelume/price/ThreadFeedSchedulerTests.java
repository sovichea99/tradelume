package com.tradelume.price;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ThreadFeedSchedulerTests {

	private final ThreadFeedScheduler scheduler = new ThreadFeedScheduler();

	@RepeatedTest(20)
	void runsWhatIsDueBeforeClosing() {
		AtomicInteger runs = new AtomicInteger();
		this.scheduler.schedule(runs::incrementAndGet, Duration.ofHours(1));
		this.scheduler.every(runs::incrementAndGet, Duration.ofHours(1));
		this.scheduler.execute(() -> sleep(20));
		this.scheduler.execute(runs::incrementAndGet);

		this.scheduler.close();

		assertThat(runs).hasValue(1);
		this.scheduler.execute(runs::incrementAndGet);
		this.scheduler.schedule(runs::incrementAndGet, Duration.ZERO);
		assertThat(runs).hasValue(1);
	}

	@Test
	void aFailureDoesNotEndARepeatingTask() throws Exception {
		CountDownLatch runs = new CountDownLatch(3);
		this.scheduler.every(() -> {
			runs.countDown();
			throw new IllegalStateException("on purpose");
		}, Duration.ofMillis(5));
		assertThat(runs.await(5, TimeUnit.SECONDS)).isTrue();
		this.scheduler.close();
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
