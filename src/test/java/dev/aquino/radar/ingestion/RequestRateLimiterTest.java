package dev.aquino.radar.ingestion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequestRateLimiterTest {

	@Test
	void enforcesMinimumIntervalBetweenConsecutiveCalls() {
		AtomicLong nowMillis = new AtomicLong(1_000L);
		Clock fakeClock = new Clock() {
			@Override
			public ZoneOffset getZone() {
				return ZoneOffset.UTC;
			}

			@Override
			public Clock withZone(java.time.ZoneId zone) {
				return this;
			}

			@Override
			public Instant instant() {
				return Instant.ofEpochMilli(nowMillis.get());
			}
		};

		List<Long> sleptMillis = new ArrayList<>();
		RequestRateLimiter limiter = new RequestRateLimiter(
				Duration.ofMillis(500),
				fakeClock,
				ms -> {
					sleptMillis.add(ms);
					nowMillis.addAndGet(ms);
				}
		);

		limiter.acquire();
		nowMillis.addAndGet(200);
		limiter.acquire();
		nowMillis.addAndGet(600);
		limiter.acquire();

		assertThat(sleptMillis).containsExactly(300L);
	}
}
