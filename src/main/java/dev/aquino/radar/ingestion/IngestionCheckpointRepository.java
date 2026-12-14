package dev.aquino.radar.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestionCheckpointRepository extends JpaRepository<IngestionCheckpoint, Integer> {
}
