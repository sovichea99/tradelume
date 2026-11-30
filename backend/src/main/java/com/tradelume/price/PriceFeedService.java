package com.tradelume.price;

import java.time.Clock;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Service;

/** Runs the price feed for as long as the application runs. */
@Service
public class PriceFeedService implements SmartLifecycle {

	private final Supplier<PriceFeed> feeds;

	private volatile PriceFeed feed;

	private volatile boolean running;

	PriceFeedService(PriceProvider provider, PriceProperties properties, Clock clock,
			CandleService candles, ApplicationEventPublisher publisher) {
		this.feeds = () -> new PriceFeed(provider, properties.feed(), new ThreadFeedScheduler(), clock,
				RandomGenerator.getDefault(), candles, publisher::publishEvent);
		this.feed = this.feeds.get();
	}

	public PriceUpdate latest() {
		return this.feed.latest();
	}

	/** Spring may start a service again after stopping it, but a stopped feed stays stopped. */
	@Override
	public synchronized void start() {
		if (!this.running) {
			this.feed = this.feeds.get();
			this.feed.start();
			this.running = true;
		}
	}

	@Override
	public synchronized void stop() {
		if (this.running) {
			this.running = false;
			this.feed.stop();
		}
	}

	@Override
	public boolean isRunning() {
		return this.running;
	}

}
