package com.tradelume.price;

import java.time.Duration;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class ThreadFeedScheduler implements FeedScheduler {

	private static final Logger log = LoggerFactory.getLogger(ThreadFeedScheduler.class);

	private final ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1,
			Thread.ofPlatform().name("price-feed").daemon().factory());

	@Override
	public void execute(Runnable task) {
		try {
			this.executor.execute(guard(task));
		}
		catch (RejectedExecutionException ex) {
			// Closed: the feed is stopping.
		}
	}

	@Override
	public void schedule(Runnable task, Duration delay) {
		try {
			this.executor.schedule(guard(task), delay.toNanos(), TimeUnit.NANOSECONDS);
		}
		catch (RejectedExecutionException ex) {
			// Closed: the feed is stopping.
		}
	}

	@Override
	public void every(Runnable task, Duration period) {
		this.executor.scheduleAtFixedRate(guard(task), period.toNanos(), period.toNanos(), TimeUnit.NANOSECONDS);
	}

	@Override
	public void close() {
		// Waiting tasks with a delay are dropped, but what is due now still runs.
		this.executor.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);
		this.executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
		this.executor.shutdown();
		try {
			if (!this.executor.awaitTermination(5, TimeUnit.SECONDS)) {
				log.warn("The price feed did not stop in time");
			}
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	/** An exception would silently end a repeating task. */
	private static Runnable guard(Runnable task) {
		return () -> {
			try {
				task.run();
			}
			catch (RuntimeException ex) {
				log.error("A task of the price feed failed", ex);
			}
		};
	}

}
