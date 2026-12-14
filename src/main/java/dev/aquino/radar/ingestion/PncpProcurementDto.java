package dev.aquino.radar.ingestion;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Representação normalizada de uma contratação vinda do PNCP.
 * Os nomes originais do JSON do governo ficam restritos à camada de leitura do cliente HTTP.
 */
public record PncpProcurementDto(
		String pncpControlNumber,
		int modalityId,
		String objectDescription,
		String agencyCnpj,
		String agencyName,
		String stateCode,
		String municipality,
		Integer statusId,
		BigDecimal estimatedTotalValue,
		LocalDateTime publishedAt,
		LocalDateTime proposalOpeningAt,
		LocalDateTime proposalClosingAt,
		LocalDateTime updatedAt,
		String rawPayload
) {
}
