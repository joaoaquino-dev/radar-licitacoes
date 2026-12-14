package dev.aquino.radar.ingestion;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.ZoneId;
import java.util.function.LongConsumer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class IngestionConfiguration {

	private static final ZoneId BRASILIA_ZONE = ZoneId.of("America/Sao_Paulo");

	@Bean
	@ConditionalOnMissingBean
	Clock ingestionClock() {
		return Clock.system(BRASILIA_ZONE);
	}

	@Bean
	@ConditionalOnMissingBean
	RequestRateLimiter pncpRateLimiter(PncpProperties properties, Clock clock) {
		return new RequestRateLimiter(properties.minRequestInterval(), clock, threadSleeper());
	}

	@Bean
	@ConditionalOnMissingBean
	PncpClient pncpClient(
			PncpProperties properties,
			ObjectMapper objectMapper,
			RequestRateLimiter rateLimiter
	) {
		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(properties.connectTimeout())
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.readTimeout());

		RestClient restClient = RestClient.builder()
				.baseUrl(properties.baseUrl())
				.requestFactory(requestFactory)
				.build();

		return new HttpPncpClient(restClient, objectMapper, properties, rateLimiter, threadSleeper());
	}

	private static LongConsumer threadSleeper() {
		return millis -> {
			if (millis <= 0L) {
				return;
			}
			try {
				Thread.sleep(millis);
			} catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new PncpClientException("Thread interrompida durante espera do cliente PNCP", ex);
			}
		};
	}
}
