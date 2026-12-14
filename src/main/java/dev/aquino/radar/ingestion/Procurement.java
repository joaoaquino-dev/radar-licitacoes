package dev.aquino.radar.ingestion;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "procurement")
public class Procurement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "pncp_control_number", nullable = false, length = 64, unique = true)
	private String pncpControlNumber;

	@Column(name = "modality_id", nullable = false)
	private int modalityId;

	@Column(name = "object_description", nullable = false, columnDefinition = "text")
	private String objectDescription;

	@Column(name = "agency_cnpj", length = 14)
	private String agencyCnpj;

	@Column(name = "agency_name", columnDefinition = "text")
	private String agencyName;

	@Column(name = "state_code", length = 2)
	private String stateCode;

	@Column(name = "municipality", columnDefinition = "text")
	private String municipality;

	@Column(name = "status_id")
	private Integer statusId;

	@Column(name = "estimated_total_value", precision = 18, scale = 2)
	private BigDecimal estimatedTotalValue;

	@Column(name = "published_at")
	private LocalDateTime publishedAt;

	@Column(name = "proposal_opening_at")
	private LocalDateTime proposalOpeningAt;

	@Column(name = "proposal_closing_at")
	private LocalDateTime proposalClosingAt;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "raw_payload", nullable = false, columnDefinition = "jsonb")
	private String rawPayload;

	@Column(name = "ingested_at", nullable = false)
	private Instant ingestedAt;

	protected Procurement() {
	}

	public Long getId() {
		return id;
	}

	public String getPncpControlNumber() {
		return pncpControlNumber;
	}

	public int getModalityId() {
		return modalityId;
	}

	public String getObjectDescription() {
		return objectDescription;
	}

	public String getAgencyCnpj() {
		return agencyCnpj;
	}

	public String getAgencyName() {
		return agencyName;
	}

	public String getStateCode() {
		return stateCode;
	}

	public String getMunicipality() {
		return municipality;
	}

	public Integer getStatusId() {
		return statusId;
	}

	public BigDecimal getEstimatedTotalValue() {
		return estimatedTotalValue;
	}

	public LocalDateTime getPublishedAt() {
		return publishedAt;
	}

	public LocalDateTime getProposalOpeningAt() {
		return proposalOpeningAt;
	}

	public LocalDateTime getProposalClosingAt() {
		return proposalClosingAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public String getRawPayload() {
		return rawPayload;
	}

	public Instant getIngestedAt() {
		return ingestedAt;
	}
}
