package dev.aquino.radar.ingestion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcurementRepository extends JpaRepository<Procurement, Long> {

	Optional<Procurement> findByPncpControlNumber(String pncpControlNumber);

	/**
	 * Insere ou atualiza a contratação de forma idempotente pela chave natural do PNCP.
	 * Só sobrescreve a linha existente quando a data de atualização recebida for mais nova.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO procurement (
			    pncp_control_number,
			    modality_id,
			    object_description,
			    agency_cnpj,
			    agency_name,
			    state_code,
			    municipality,
			    status_id,
			    estimated_total_value,
			    published_at,
			    proposal_opening_at,
			    proposal_closing_at,
			    updated_at,
			    raw_payload
			) VALUES (
			    :pncpControlNumber,
			    :modalityId,
			    :objectDescription,
			    :agencyCnpj,
			    :agencyName,
			    :stateCode,
			    :municipality,
			    :statusId,
			    :estimatedTotalValue,
			    :publishedAt,
			    :proposalOpeningAt,
			    :proposalClosingAt,
			    :updatedAt,
			    CAST(:rawPayload AS jsonb)
			)
			ON CONFLICT (pncp_control_number) DO UPDATE SET
			    modality_id = EXCLUDED.modality_id,
			    object_description = EXCLUDED.object_description,
			    agency_cnpj = EXCLUDED.agency_cnpj,
			    agency_name = EXCLUDED.agency_name,
			    state_code = EXCLUDED.state_code,
			    municipality = EXCLUDED.municipality,
			    status_id = EXCLUDED.status_id,
			    estimated_total_value = EXCLUDED.estimated_total_value,
			    published_at = EXCLUDED.published_at,
			    proposal_opening_at = EXCLUDED.proposal_opening_at,
			    proposal_closing_at = EXCLUDED.proposal_closing_at,
			    updated_at = EXCLUDED.updated_at,
			    raw_payload = EXCLUDED.raw_payload,
			    ingested_at = now()
			WHERE procurement.updated_at < EXCLUDED.updated_at
			""", nativeQuery = true)
	void upsert(
			@Param("pncpControlNumber") String pncpControlNumber,
			@Param("modalityId") int modalityId,
			@Param("objectDescription") String objectDescription,
			@Param("agencyCnpj") String agencyCnpj,
			@Param("agencyName") String agencyName,
			@Param("stateCode") String stateCode,
			@Param("municipality") String municipality,
			@Param("statusId") Integer statusId,
			@Param("estimatedTotalValue") BigDecimal estimatedTotalValue,
			@Param("publishedAt") LocalDateTime publishedAt,
			@Param("proposalOpeningAt") LocalDateTime proposalOpeningAt,
			@Param("proposalClosingAt") LocalDateTime proposalClosingAt,
			@Param("updatedAt") LocalDateTime updatedAt,
			@Param("rawPayload") String rawPayload
	);
}
