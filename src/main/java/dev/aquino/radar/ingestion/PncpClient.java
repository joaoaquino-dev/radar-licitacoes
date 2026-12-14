package dev.aquino.radar.ingestion;

public interface PncpClient {

	ProcurementPage fetchPage(PncpQuery query);
}
