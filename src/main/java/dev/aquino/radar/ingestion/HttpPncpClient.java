package dev.aquino.radar.ingestion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongConsumer;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class HttpPncpClient implements PncpClient {

	private static final DateTimeFormatter PNCP_DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

	private final RestClient restClient;
	private final ObjectMapper objectMapper;
	private final PncpProperties properties;
	private final RequestRateLimiter rateLimiter;
	private final LongConsumer sleeper;

	public HttpPncpClient(
			RestClient restClient,
			ObjectMapper objectMapper,
			PncpProperties properties,
			RequestRateLimiter rateLimiter,
			LongConsumer sleeper
	) {
		this.restClient = restClient;
		this.objectMapper = objectMapper;
		this.properties = properties;
		this.rateLimiter = rateLimiter;
		this.sleeper = sleeper;
	}

	@Override
	public ProcurementPage fetchPage(PncpQuery query) {
		int maxAttempts = properties.maxAttempts();
		RuntimeException lastFailure = null;

		for (int attempt = 1; attempt <= maxAttempts; attempt++) {
			rateLimiter.acquire();
			try {
				ResponseEntity<byte[]> response = restClient.get()
						.uri(uriBuilder -> uriBuilder
								.path("/contratacoes/publicacao")
								.queryParam("dataInicial", query.startDate().format(PNCP_DATE_FORMAT))
								.queryParam("dataFinal", query.endDate().format(PNCP_DATE_FORMAT))
								.queryParam("codigoModalidadeContratacao", query.modalityId())
								.queryParam("pagina", query.page())
								.queryParam("tamanhoPagina", query.pageSize())
								.build())
						.retrieve()
						.toEntity(byte[].class);

				return parseResponse(response, query.page());
			} catch (HttpClientErrorException ex) {
				// Erros 4xx não são recuperáveis com retry
				throw new PncpClientException(
						"Erro HTTP " + ex.getStatusCode().value() + " ao consultar o PNCP", ex
				);
			} catch (HttpServerErrorException ex) {
				lastFailure = new PncpClientException(
						"Erro HTTP " + ex.getStatusCode().value() + " no servidor do PNCP após " + attempt + " tentativa(s)",
						ex
				);
			} catch (ResourceAccessException ex) {
				lastFailure = new PncpClientException(
						"Falha de comunicação ou timeout ao consultar o PNCP após " + attempt + " tentativa(s)",
						ex
				);
			}

			if (attempt < maxAttempts) {
				sleeper.accept(computeBackoffMillis(attempt));
			}
		}

		throw lastFailure;
	}

	private long computeBackoffMillis(int attempt) {
		long baseMillis = Math.max(0L, properties.initialBackoff().toMillis());
		if (baseMillis == 0L) {
			return 0L;
		}
		long exponential = baseMillis * (1L << (attempt - 1));
		long jitterBound = Math.max(1L, exponential / 5);
		return exponential + ThreadLocalRandom.current().nextLong(jitterBound);
	}

	private ProcurementPage parseResponse(ResponseEntity<byte[]> response, int requestedPage) {
		HttpStatusCode status = response.getStatusCode();
		byte[] body = response.getBody();
		if (status.value() == 204 || body == null || body.length == 0) {
			return ProcurementPage.empty(requestedPage);
		}

		try {
			JsonNode root = objectMapper.readTree(body);
			boolean empty = root.path("empty").asBoolean(false);
			int totalRecords = root.path("totalRegistros").asInt(0);
			int totalPages = root.path("totalPaginas").asInt(0);
			int currentPage = root.path("numeroPagina").asInt(requestedPage);
			int remainingPages = root.path("paginasRestantes").asInt(0);

			JsonNode dataNode = root.path("data");
			List<PncpProcurementDto> items = new ArrayList<>();
			if (dataNode.isArray()) {
				for (JsonNode itemNode : dataNode) {
					items.add(toDto(itemNode));
				}
			}

			if (empty || items.isEmpty()) {
				return new ProcurementPage(List.of(), totalRecords, totalPages, currentPage, remainingPages, true);
			}
			return new ProcurementPage(List.copyOf(items), totalRecords, totalPages, currentPage, remainingPages, false);
		} catch (Exception ex) {
			throw new PncpClientException("Falha ao interpretar resposta JSON do PNCP", ex);
		}
	}

	private PncpProcurementDto toDto(JsonNode node) {
		JsonNode agency = node.path("orgaoEntidade");
		JsonNode unit = node.path("unidadeOrgao");
		LocalDateTime publishedAt = dateTimeOrNull(node, "dataPublicacaoPncp");
		LocalDateTime updatedAt = resolveUpdatedAt(node, publishedAt);

		return new PncpProcurementDto(
				textOrNull(node, "numeroControlePNCP"),
				node.path("modalidadeId").asInt(),
				textOrEmpty(node, "objetoCompra"),
				textOrNull(agency, "cnpj"),
				textOrNull(agency, "razaoSocial"),
				textOrNull(unit, "ufSigla"),
				textOrNull(unit, "municipioNome"),
				intOrNull(node, "situacaoCompraId"),
				decimalOrNull(node, "valorTotalEstimado"),
				publishedAt,
				dateTimeOrNull(node, "dataAberturaProposta"),
				dateTimeOrNull(node, "dataEncerramentoProposta"),
				updatedAt,
				node.toString()
		);
	}

	private LocalDateTime resolveUpdatedAt(JsonNode node, LocalDateTime publishedAt) {
		LocalDateTime updatedAt = dateTimeOrNull(node, "dataAtualizacao");
		if (updatedAt != null) {
			return updatedAt;
		}
		if (publishedAt != null) {
			return publishedAt;
		}
		LocalDateTime includedAt = dateTimeOrNull(node, "dataInclusao");
		if (includedAt != null) {
			return includedAt;
		}
		return LocalDateTime.of(1970, 1, 1, 0, 0);
	}

	private String textOrEmpty(JsonNode parent, String field) {
		String text = textOrNull(parent, field);
		return text != null ? text : "";
	}

	private String textOrNull(JsonNode parent, String field) {
		JsonNode value = parent.path(field);
		if (value.isMissingNode() || value.isNull()) {
			return null;
		}
		String text = value.asString();
		return text.isBlank() ? null : text;
	}

	private Integer intOrNull(JsonNode parent, String field) {
		JsonNode value = parent.path(field);
		if (value.isMissingNode() || value.isNull()) {
			return null;
		}
		return value.asInt();
	}

	private BigDecimal decimalOrNull(JsonNode parent, String field) {
		JsonNode value = parent.path(field);
		if (value.isMissingNode() || value.isNull()) {
			return null;
		}
		return value.decimalValue();
	}

	private LocalDateTime dateTimeOrNull(JsonNode parent, String field) {
		String raw = textOrNull(parent, field);
		if (raw == null) {
			return null;
		}
		try {
			return LocalDateTime.parse(raw);
		} catch (DateTimeParseException ex) {
			return OffsetDateTime.parse(raw).toLocalDateTime();
		}
	}
}
