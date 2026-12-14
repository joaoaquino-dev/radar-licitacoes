package dev.aquino.radar.ingestion;

import java.util.List;

public record ProcurementPage(
		List<PncpProcurementDto> items,
		int totalRecords,
		int totalPages,
		int currentPage,
		int remainingPages,
		boolean empty
) {

	public static ProcurementPage empty(int page) {
		return new ProcurementPage(List.of(), 0, 0, page, 0, true);
	}
}
