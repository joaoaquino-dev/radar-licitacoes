package dev.aquino.radar.ingestion;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "radar.ingestion.enabled", havingValue = "true")
public class IngestionScheduler {

	private final IngestionService ingestionService;

	public IngestionScheduler(IngestionService ingestionService) {
		this.ingestionService = ingestionService;
	}

	@Scheduled(cron = "${radar.ingestion.cron:0 0 */6 * * *}")
	public void runScheduledIngestion() {
		ingestionService.syncAll();
	}
}
