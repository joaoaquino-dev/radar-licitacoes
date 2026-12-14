package dev.aquino.radar.ingestion;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "radar.ingestion")
public record IngestionProperties(
		boolean enabled,
		String cron,
		int retentionDays,
		List<Integer> modalities
) {

	public IngestionProperties {
		if (cron == null || cron.isBlank()) {
			cron = "0 0 */6 * * *";
		}
		if (retentionDays <= 0) {
			retentionDays = 60;
		}
		if (modalities == null || modalities.isEmpty()) {
			// 6: Pregão Eletrônico, 8: Dispensa, 4: Concorrência Eletrônica
			modalities = List.of(6, 8, 4);
		}
	}
}
