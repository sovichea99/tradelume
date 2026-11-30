package com.tradelume.price;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@Timeout(20)
class FakePriceProviderTests {

	private final TestClock clock = new TestClock();

	private final FakePriceProvider provider = provider(Duration.ZERO, Duration.ZERO);

	private final Recorder recorder = new Recorder();

	@AfterEach
	void disconnect() {
		this.provider.dropConnections();
	}

	@Test
	void sendsTicksWithTheTimeOfTheClock() {
		this.provider.connect(this.recorder);
		await(() -> this.recorder.ticks.size() >= 5);
		assertThat(this.recorder.ticks).allSatisfy((tick) -> assertThat(tick.time()).isEqualTo(this.clock.now));
		assertThat(this.recorder.lost).isEmpty();
	}

	@Test
	void sendsNothingAfterClose() throws Exception {
		PriceConnection connection = this.provider.connect(this.recorder);
		await(() -> !this.recorder.ticks.isEmpty());
		assertThat(this.provider.openConnections()).isOne();

		connection.close();
		int count = this.recorder.ticks.size();
		Thread.sleep(100);
		connection.close();
		this.provider.dropConnections();

		assertThat(this.recorder.ticks).hasSize(count);
		assertThat(this.recorder.lost).isEmpty();
		assertThat(this.provider.openConnections()).isZero();
	}

	@Test
	void canBeClosedByItsListener() throws Exception {
		AtomicReference<PriceConnection> connection = new AtomicReference<>();
		AtomicInteger calls = new AtomicInteger();
		connection.set(this.provider.connect(new Recorder() {
			@Override
			public void onTick(Tick tick) {
				if (connection.get() != null && calls.incrementAndGet() == 3) {
					connection.get().close();
				}
			}
		}));
		await(() -> calls.get() >= 3);
		Thread.sleep(100);
		assertThat(calls).hasValue(3);
	}

	@Test
	void canFallSilentAndResume() throws Exception {
		this.provider.connect(this.recorder);
		await(() -> !this.recorder.ticks.isEmpty());

		this.provider.pause();
		Thread.sleep(50);
		int count = this.recorder.ticks.size();
		Thread.sleep(100);
		assertThat(this.recorder.ticks).hasSize(count);
		assertThat(this.recorder.lost).isEmpty();

		this.provider.resume();
		await(() -> this.recorder.ticks.size() > count);
	}

	@Test
	void pausesOnSchedule() throws Exception {
		FakePriceProvider scheduled = provider(Duration.ofSeconds(60), Duration.ofSeconds(30));
		PriceConnection connection = scheduled.connect(this.recorder);
		for (int cycle = 0; cycle < 2; cycle++) {
			expectTicks(true);
			this.clock.advance(Duration.ofSeconds(59));
			expectTicks(true);
			this.clock.advance(Duration.ofSeconds(1));
			expectTicks(false);
			this.clock.advance(Duration.ofSeconds(29));
			expectTicks(false);
			this.clock.advance(Duration.ofSeconds(1));
		}
		connection.close();
	}

	@Test
	void reportsALostConnectionOnce() throws Exception {
		this.provider.connect(this.recorder);
		await(() -> !this.recorder.ticks.isEmpty());

		this.provider.dropConnections();
		this.provider.dropConnections();
		int count = this.recorder.ticks.size();
		Thread.sleep(100);

		assertThat(this.recorder.lost).hasSize(1);
		assertThat(this.recorder.ticks).hasSize(count);
		assertThat(this.provider.openConnections()).isZero();
	}

	@Test
	void canRefuseConnections() {
		this.provider.refuseConnections(true);
		assertThatExceptionOfType(PriceProviderException.class).isThrownBy(() -> this.provider.connect(this.recorder));
		assertThat(this.provider.openConnections()).isZero();

		this.provider.refuseConnections(false);
		this.provider.connect(this.recorder);
		await(() -> !this.recorder.ticks.isEmpty());
	}

	@Test
	void aFailingListenerDoesNotStopTheTicks() {
		AtomicInteger calls = new AtomicInteger();
		this.provider.connect(new Recorder() {
			@Override
			public void onTick(Tick tick) {
				calls.incrementAndGet();
				throw new IllegalStateException("on purpose");
			}
		});
		await(() -> calls.get() >= 3);
	}

	@Test
	void connectionsAreIndependent() {
		Recorder second = new Recorder();
		PriceConnection connection = this.provider.connect(this.recorder);
		this.provider.connect(second);
		connection.close();
		int count = second.ticks.size();
		await(() -> second.ticks.size() > count + 3);
	}

	private void expectTicks(boolean expected) throws InterruptedException {
		// A tick that was already on its way may still arrive
		Thread.sleep(20);
		int count = this.recorder.ticks.size();
		if (expected) {
			await(() -> this.recorder.ticks.size() > count);
		}
		else {
			Thread.sleep(60);
			assertThat(this.recorder.ticks).hasSize(count);
		}
	}

	private FakePriceProvider provider(Duration pauseEvery, Duration pauseFor) {
		return new FakePriceProvider(new PriceProperties.Fake(Duration.ofMillis(2), pauseEvery, pauseFor), this.clock,
				new Random(1));
	}

	private static void await(BooleanSupplier condition) {
		while (!condition.getAsBoolean()) {
			Thread.onSpinWait();
		}
	}

	private static class Recorder implements PriceListener {

		final List<Tick> ticks = new CopyOnWriteArrayList<>();

		final List<Throwable> lost = new CopyOnWriteArrayList<>();

		@Override
		public void onTick(Tick tick) {
			this.ticks.add(tick);
		}

		@Override
		public void onLost(Throwable cause) {
			this.lost.add(cause);
		}

	}

	private static final class TestClock extends Clock {

		private volatile Instant now = Instant.parse("2026-11-30T08:00:00Z");

		void advance(Duration duration) {
			this.now = this.now.plus(duration);
		}

		@Override
		public Instant instant() {
			return this.now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

}
