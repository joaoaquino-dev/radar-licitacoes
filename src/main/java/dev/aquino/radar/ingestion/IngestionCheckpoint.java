package dev.aquino.radar.ingestion;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ingestion_checkpoint")
public class IngestionCheckpoint {

	@Id
	@Column(name = "modality_id")
	private Integer modalityId;

	@Column(name = "window_start", nullable = false)
	private LocalDate windowStart;

	@Column(name = "window_end", nullable = false)
	private LocalDate windowEnd;

	@Column(name = "last_page", nullable = false)
	private int lastPage;

	@Column(name = "completed_until")
	private LocalDate completedUntil;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected IngestionCheckpoint() {
	}

	public IngestionCheckpoint(
			Integer modalityId,
			LocalDate windowStart,
			LocalDate windowEnd,
			int lastPage,
			LocalDate completedUntil,
			Instant updatedAt
	) {
		this.modalityId = modalityId;
		this.windowStart = windowStart;
		this.windowEnd = windowEnd;
		this.lastPage = lastPage;
		this.completedUntil = completedUntil;
		this.updatedAt = updatedAt;
	}

	public Integer getModalityId() {
		return modalityId;
	}

	public LocalDate getWindowStart() {
		return windowStart;
	}

	public LocalDate getWindowEnd() {
		return windowEnd;
	}

	public int getLastPage() {
		return lastPage;
	}

	public LocalDate getCompletedUntil() {
		return completedUntil;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void markPageCompleted(LocalDate windowStart, LocalDate windowEnd, int page, Instant now) {
		this.windowStart = windowStart;
		this.windowEnd = windowEnd;
		this.lastPage = page;
		this.updatedAt = now;
	}

	public void markWindowCompleted(LocalDate windowStart, LocalDate windowEnd, Instant now) {
		this.windowStart = windowStart;
		this.windowEnd = windowEnd;
		this.lastPage = 0;
		this.completedUntil = windowEnd;
		this.updatedAt = now;
	}
}
