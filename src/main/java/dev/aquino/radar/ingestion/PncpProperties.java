package dev.aquino.radar.ingestion;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "radar.pncp")
public record PncpProperties(
		String baseUrl,
		Duration connectTimeout,
		Duration readTimeout,
		int maxAttempts,
		Duration initialBackoff,
		Duration minRequestInterval,
		int pageSize
) {

	public PncpProperties {
		if (baseUrl == null || baseUrl.isBlank()) {
			baseUrl = "https://pncp.gov.br/api/consulta/v1";
		}
		if (connectTimeout == null) {
			connectTimeout = Duration.ofSeconds(5);
		}
		if (readTimeout == null) {
			readTimeout = Duration.ofSeconds(30);
		}
		if (maxAttempts <= 0) {
			maxAttempts = 3;
		}
		if (initialBackoff == null) {
			initialBackoff = Duration.ofSeconds(1);
		}
		if (minRequestInterval == null) {
			minRequestInterval = Duration.ofMillis(500);
		}
		if (pageSize <= 0) {
			pageSize = 50;
		}
	}
}
