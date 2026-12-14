package dev.aquino.radar.ingestion;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpPncpClientTest {

	private HttpServer server;
	private String baseUrl;
	private byte[] page1Fixture;

	@BeforeEach
	void setUp() throws IOException {
		page1Fixture = Files.readAllBytes(Path.of("src/test/resources/fixtures/pncp-contratacoes-pagina1.json"));
		server = HttpServer.create(new InetSocketAddress(0), 0);
		server.start();
		baseUrl = "http://localhost:" + server.getAddress().getPort();
	}

	@AfterEach
	void tearDown() {
		if (server != null) {
			server.stop(0);
		}
	}

	private HttpPncpClient createClient(List<Long> sleptBackoffs) {
		PncpProperties properties = new PncpProperties(
				baseUrl,
				Duration.ofSeconds(2),
				Duration.ofSeconds(2),
				3,
				Duration.ofMillis(100),
				Duration.ZERO,
				10
		);
		RestClient restClient = RestClient.builder().baseUrl(baseUrl).build();
		RequestRateLimiter noOpLimiter = new RequestRateLimiter(Duration.ZERO, Clock.systemUTC(), ms -> {
		});
		return new HttpPncpClient(restClient, new ObjectMapper(), properties, noOpLimiter, sleptBackoffs::add);
	}

	private PncpQuery sampleQuery() {
		return new PncpQuery(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), 6, 1, 10);
	}

	@Test
	void parsesRealFixturePageWithAllMetadataAndItems() {
		AtomicReference<String> capturedQuery = new AtomicReference<>();
		server.createContext("/contratacoes/publicacao", exchange -> {
			capturedQuery.set(exchange.getRequestURI().getQuery());
			exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
			exchange.sendResponseHeaders(200, page1Fixture.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(page1Fixture);
			}
		});

		HttpPncpClient client = createClient(new ArrayList<>());
		ProcurementPage page = client.fetchPage(sampleQuery());

		assertThat(capturedQuery.get())
				.contains("dataInicial=20261201")
				.contains("dataFinal=20261201")
				.contains("codigoModalidadeContratacao=6")
				.contains("pagina=1")
				.contains("tamanhoPagina=10");
		assertThat(page.empty()).isFalse();
		assertThat(page.totalPages()).isEqualTo(1124);
		assertThat(page.totalRecords()).isEqualTo(11238);
		assertThat(page.currentPage()).isEqualTo(1);
		assertThat(page.items()).hasSize(10);

		PncpProcurementDto first = page.items().getFirst();
		assertThat(first.pncpControlNumber()).isEqualTo("95595120000195-1-000094/2026");
		assertThat(first.modalityId()).isEqualTo(6);
		assertThat(first.agencyCnpj()).isEqualTo("95595120000195");
		assertThat(first.stateCode()).isEqualTo("PR");
		assertThat(first.municipality()).isEqualTo("Diamante do Sul");
		assertThat(first.rawPayload()).contains("95595120000195-1-000094/2026");
	}

	@Test
	void treatsHttp204WithEmptyBodyAsEmptyPage() {
		server.createContext("/contratacoes/publicacao", exchange -> {
			exchange.sendResponseHeaders(204, -1);
			exchange.close();
		});

		HttpPncpClient client = createClient(new ArrayList<>());
		ProcurementPage page = client.fetchPage(sampleQuery());

		assertThat(page.empty()).isTrue();
		assertThat(page.items()).isEmpty();
		assertThat(page.currentPage()).isEqualTo(1);
	}

	@Test
	void retriesOn5xxAndSucceedsWhenServerRecovers() {
		AtomicInteger calls = new AtomicInteger();
		server.createContext("/contratacoes/publicacao", exchange -> {
			int attempt = calls.incrementAndGet();
			if (attempt <= 2) {
				exchange.sendResponseHeaders(503, -1);
				exchange.close();
				return;
			}
			exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
			exchange.sendResponseHeaders(200, page1Fixture.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(page1Fixture);
			}
		});

		List<Long> sleptBackoffs = new ArrayList<>();
		HttpPncpClient client = createClient(sleptBackoffs);
		ProcurementPage page = client.fetchPage(sampleQuery());

		assertThat(calls.get()).isEqualTo(3);
		assertThat(sleptBackoffs).hasSize(2);
		assertThat(page.items()).hasSize(10);
	}

	@Test
	void throwsExceptionAfterExhaustingRetriesOn5xx() {
		AtomicInteger calls = new AtomicInteger();
		server.createContext("/contratacoes/publicacao", exchange -> {
			calls.incrementAndGet();
			exchange.sendResponseHeaders(503, -1);
			exchange.close();
		});

		HttpPncpClient client = createClient(new ArrayList<>());

		assertThatThrownBy(() -> client.fetchPage(sampleQuery()))
				.isInstanceOf(PncpClientException.class)
				.hasMessageContaining("503");
		assertThat(calls.get()).isEqualTo(3);
	}

	@Test
	void doesNotRetryOn4xxClientErrors() {
		AtomicInteger calls = new AtomicInteger();
		server.createContext("/contratacoes/publicacao", exchange -> {
			calls.incrementAndGet();
			exchange.sendResponseHeaders(400, -1);
			exchange.close();
		});

		HttpPncpClient client = createClient(new ArrayList<>());

		assertThatThrownBy(() -> client.fetchPage(sampleQuery()))
				.isInstanceOf(PncpClientException.class)
				.hasMessageContaining("400");
		assertThat(calls.get()).isEqualTo(1);
	}

	@Test
	void appliesSafeFallbacksWhenUpdatedAtIsNullAndObjectDescriptionIsBlank() {
		String json = """
				{
				  "data": [
				    {
				      "numeroControlePNCP": "11111111000100-1-000001/2026",
				      "modalidadeId": 6,
				      "objetoCompra": "   ",
				      "dataPublicacaoPncp": "2026-12-01T08:30:00",
				      "dataInclusao": "2026-11-30T10:00:00",
				      "dataAtualizacao": null
				    },
				    {
				      "numeroControlePNCP": "11111111000100-1-000002/2026",
				      "modalidadeId": 6,
				      "objetoCompra": null,
				      "dataPublicacaoPncp": null,
				      "dataInclusao": "2026-11-29T15:45:00",
				      "dataAtualizacao": null
				    }
				  ],
				  "totalRegistros": 2,
				  "totalPaginas": 1,
				  "numeroPagina": 1,
				  "paginasRestantes": 0,
				  "empty": false
				}
				""";
		byte[] payload = json.getBytes(StandardCharsets.UTF_8);
		server.createContext("/contratacoes/publicacao", exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
			exchange.sendResponseHeaders(200, payload.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(payload);
			}
		});

		HttpPncpClient client = createClient(new ArrayList<>());
		ProcurementPage page = client.fetchPage(sampleQuery());

		assertThat(page.items()).hasSize(2);

		PncpProcurementDto first = page.items().get(0);
		assertThat(first.objectDescription()).isEqualTo("");
		assertThat(first.updatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 30, 0));

		PncpProcurementDto second = page.items().get(1);
		assertThat(second.objectDescription()).isEqualTo("");
		assertThat(second.updatedAt()).isEqualTo(LocalDateTime.of(2026, 11, 29, 15, 45, 0));
	}
}
