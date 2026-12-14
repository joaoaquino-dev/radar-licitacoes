package dev.aquino.radar.ingestion;

import java.time.LocalDate;

public record PncpQuery(
		LocalDate startDate,
		LocalDate endDate,
		int modalityId,
		int page,
		int pageSize
) {
}
