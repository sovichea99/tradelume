package com.tradelume.price;

import java.time.Duration;

/** Runs the tasks of the feed one after the other, never two at once. */
interface FeedScheduler {

	void execute(Runnable task);

	void schedule(Runnable task, Duration delay);

	void every(Runnable task, Duration period);

	/** Runs what is due, drops what is not. Returns when that is done, or after a few seconds. */
	void close();

}
