package dev.aquino.radar.ingestion;

public class PncpClientException extends RuntimeException {

	public PncpClientException(String message) {
		super(message);
	}

	public PncpClientException(String message, Throwable cause) {
		super(message, cause);
	}
}
