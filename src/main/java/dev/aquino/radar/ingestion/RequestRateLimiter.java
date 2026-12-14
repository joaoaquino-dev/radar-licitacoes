package dev.aquino.radar.ingestion;

import java.time.Clock;
import java.time.Duration;
import java.util.function.LongConsumer;

public class RequestRateLimiter {

	private final long minIntervalMillis;
	private final Clock clock;
	private final LongConsumer sleeper;
	private long lastRequestMillis = -1L;

	public RequestRateLimiter(Duration minInterval, Clock clock, LongConsumer sleeper) {
		this.minIntervalMillis = minInterval == null ? 0L : Math.max(0L, minInterval.toMillis());
		this.clock = clock;
		this.sleeper = sleeper;
	}

	public synchronized void acquire() {
		if (minIntervalMillis <= 0L) {
			return;
		}
		long now = clock.millis();
		if (lastRequestMillis >= 0L) {
			long elapsed = now - lastRequestMillis;
			long remaining = minIntervalMillis - elapsed;
			if (remaining > 0L) {
				sleeper.accept(remaining);
			}
		}
		lastRequestMillis = clock.millis();
	}
}
