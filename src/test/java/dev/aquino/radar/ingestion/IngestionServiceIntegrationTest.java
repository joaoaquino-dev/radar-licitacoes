package dev.aquino.radar.ingestion;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.sun.net.httpserver.HttpServer;
import dev.aquino.radar.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class IngestionServiceIntegrationTest {

	private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
	private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-14T12:00:00Z"), BRASILIA);

	@Autowired
	private ProcurementRepository procurementRepository;

	@Autowired
	private IngestionCheckpointRepository checkpointRepository;

	@Autowired
	private TransactionTemplate transactionTemplate;

	@Autowired
	private ObjectMapper objectMapper;

	private List<PncpProcurementDto> fixtureItems;

	@BeforeEach
	void setUp() throws IOException {
		procurementRepository.deleteAll();
		checkpointRepository.deleteAll();
		fixtureItems = loadFixtureItems();
	}

	private List<PncpProcurementDto> loadFixtureItems() throws IOException {
		byte[] fixtureBytes = Files.readAllBytes(Path.of("src/test/resources/fixtures/pncp-contratacoes-pagina1.json"));
		HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
		server.createContext("/contratacoes/publicacao", exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
			exchange.sendResponseHeaders(200, fixtureBytes.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(fixtureBytes);
			}
		});
		server.start();
		try {
			String baseUrl = "http://localhost:" + server.getAddress().getPort();
			PncpProperties props = new PncpProperties(
					baseUrl, Duration.ofSeconds(2), Duration.ofSeconds(2), 1, Duration.ZERO, Duration.ZERO, 10
			);
			HttpPncpClient parserClient = new HttpPncpClient(
					RestClient.builder().baseUrl(baseUrl).build(),
					objectMapper,
					props,
					new RequestRateLimiter(Duration.ZERO, FIXED_CLOCK, ms -> {
					}),
					ms -> {
					}
			);
			return parserClient.fetchPage(new PncpQuery(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), 6, 1, 10))
					.items();
		} finally {
			server.stop(0);
		}
	}

	private IngestionService createService(Function<PncpQuery, ProcurementPage> handler) {
		return createService(List.of(6), handler);
	}

	private IngestionService createService(List<Integer> modalities, Function<PncpQuery, ProcurementPage> handler) {
		PncpClient fakeClient = handler::apply;
		PncpProperties pncpProperties = new PncpProperties(
				"http://unused", Duration.ofSeconds(1), Duration.ofSeconds(1), 1, Duration.ZERO, Duration.ZERO, 10
		);
		IngestionProperties ingestionProperties = new IngestionProperties(false, "0 0 */6 * * *", 60, modalities);
		return new IngestionService(
				fakeClient,
				procurementRepository,
				checkpointRepository,
				pncpProperties,
				ingestionProperties,
				transactionTemplate,
				FIXED_CLOCK
		);
	}

	@Test
	void reingestingSamePageTwiceDoesNotDuplicateRows() {
		IngestionService service = createService(query ->
				new ProcurementPage(fixtureItems, fixtureItems.size(), 1, 1, 0, false));

		service.syncModality(6);
		service.syncModality(6);

		assertThat(procurementRepository.count()).isEqualTo(10);
	}

	@Test
	void updatesRowOnlyWhenIncomingUpdatedAtIsNewer() {
		PncpProcurementDto original = fixtureItems.getFirst();
		IngestionService initialService = createService(query ->
				new ProcurementPage(List.of(original), 1, 1, 1, 0, false));
		initialService.syncModality(6);

		// Atualização mais nova deve sobrescrever
		PncpProcurementDto newer = new PncpProcurementDto(
				original.pncpControlNumber(),
				original.modalityId(),
				"OBJETO ATUALIZADO PELO PNCP",
				original.agencyCnpj(),
				original.agencyName(),
				original.stateCode(),
				original.municipality(),
				original.statusId(),
				original.estimatedTotalValue(),
				original.publishedAt(),
				original.proposalOpeningAt(),
				original.proposalClosingAt(),
				original.updatedAt().plusHours(2),
				original.rawPayload()
		);
		createService(query -> new ProcurementPage(List.of(newer), 1, 1, 1, 0, false)).syncModality(6);

		Procurement afterNewer = procurementRepository.findByPncpControlNumber(original.pncpControlNumber()).orElseThrow();
		assertThat(afterNewer.getObjectDescription()).isEqualTo("OBJETO ATUALIZADO PELO PNCP");
		assertThat(afterNewer.getUpdatedAt()).isEqualTo(newer.updatedAt());

		// Atualização mais antiga deve ser ignorada
		PncpProcurementDto older = new PncpProcurementDto(
				original.pncpControlNumber(),
				original.modalityId(),
				"VERSAO ANTIGA QUE NAO DEVE SOBRESCREVER",
				original.agencyCnpj(),
				original.agencyName(),
				original.stateCode(),
				original.municipality(),
				original.statusId(),
				original.estimatedTotalValue(),
				original.publishedAt(),
				original.proposalOpeningAt(),
				original.proposalClosingAt(),
				LocalDateTime.of(2026, 11, 1, 0, 0, 0),
				original.rawPayload()
		);
		createService(query -> new ProcurementPage(List.of(older), 1, 1, 1, 0, false)).syncModality(6);

		Procurement afterOlder = procurementRepository.findByPncpControlNumber(original.pncpControlNumber()).orElseThrow();
		assertThat(afterOlder.getObjectDescription()).isEqualTo("OBJETO ATUALIZADO PELO PNCP");
		assertThat(afterOlder.getUpdatedAt()).isEqualTo(newer.updatedAt());
	}

	@Test
	void resumesFromNextPageAfterFailureMidWindowWithoutRefetchingPageOne() {
		List<PncpProcurementDto> page1Items = fixtureItems.subList(0, 5);
		List<PncpProcurementDto> page2Items = fixtureItems.subList(5, 10);
		List<Integer> requestedPages = new ArrayList<>();

		// Primeira execução falha na página 2
		IngestionService failingService = createService(query -> {
			requestedPages.add(query.page());
			if (query.page() == 1) {
				return new ProcurementPage(page1Items, 10, 2, 1, 1, false);
			}
			throw new PncpClientException("Erro simulado na página 2");
		});

		assertThatThrownBy(() -> failingService.syncModality(6))
				.isInstanceOf(PncpClientException.class);

		assertThat(procurementRepository.count()).isEqualTo(5);
		IngestionCheckpoint midCheckpoint = checkpointRepository.findById(6).orElseThrow();
		assertThat(midCheckpoint.getLastPage()).isEqualTo(1);
		assertThat(midCheckpoint.getCompletedUntil()).isNull();

		// Segunda execução deve pedir apenas a página 2 e finalizar a janela
		requestedPages.clear();
		IngestionService recoveryService = createService(query -> {
			requestedPages.add(query.page());
			if (query.page() == 2) {
				return new ProcurementPage(page2Items, 10, 2, 2, 0, false);
			}
			throw new AssertionError("Não deveria requisitar novamente a página " + query.page());
		});

		recoveryService.syncModality(6);

		assertThat(requestedPages).containsExactly(2);
		assertThat(procurementRepository.count()).isEqualTo(10);

		IngestionCheckpoint finalCheckpoint = checkpointRepository.findById(6).orElseThrow();
		assertThat(finalCheckpoint.getLastPage()).isZero();
		assertThat(finalCheckpoint.getCompletedUntil()).isEqualTo(LocalDate.of(2026, 12, 14));
	}

	@Test
	void handlesEmptyFirstPageWithoutErrorAndMarksWindowCompleted() {
		IngestionService service = createService(query -> ProcurementPage.empty(query.page()));

		service.syncModality(6);

		assertThat(procurementRepository.count()).isZero();
		IngestionCheckpoint checkpoint = checkpointRepository.findById(6).orElseThrow();
		assertThat(checkpoint.getLastPage()).isZero();
		assertThat(checkpoint.getCompletedUntil()).isEqualTo(LocalDate.of(2026, 12, 14));
	}

	@Test
	void syncAllContinuesRemainingModalitiesWhenOneModalityFails() {
		PncpProcurementDto base = fixtureItems.getFirst();
		PncpProcurementDto modality8Item = new PncpProcurementDto(
				"00000000000191-1-000008/2026",
				8,
				base.objectDescription(),
				base.agencyCnpj(),
				base.agencyName(),
				base.stateCode(),
				base.municipality(),
				base.statusId(),
				base.estimatedTotalValue(),
				base.publishedAt(),
				base.proposalOpeningAt(),
				base.proposalClosingAt(),
				base.updatedAt(),
				base.rawPayload()
		);
		PncpProcurementDto modality4Item = new PncpProcurementDto(
				"00000000000191-1-000004/2026",
				4,
				base.objectDescription(),
				base.agencyCnpj(),
				base.agencyName(),
				base.stateCode(),
				base.municipality(),
				base.statusId(),
				base.estimatedTotalValue(),
				base.publishedAt(),
				base.proposalOpeningAt(),
				base.proposalClosingAt(),
				base.updatedAt(),
				base.rawPayload()
		);
		List<Integer> attemptedModalities = new ArrayList<>();

		IngestionService service = createService(List.of(6, 8, 4), query -> {
			attemptedModalities.add(query.modalityId());
			if (query.modalityId() == 6) {
				throw new PncpClientException("Erro simulado na modalidade 6");
			}
			if (query.modalityId() == 8) {
				return new ProcurementPage(List.of(modality8Item), 1, 1, 1, 0, false);
			}
			return new ProcurementPage(List.of(modality4Item), 1, 1, 1, 0, false);
		});

		service.syncAll();

		assertThat(attemptedModalities).containsExactly(6, 8, 4);
		assertThat(procurementRepository.count()).isEqualTo(2);
		assertThat(checkpointRepository.findById(6)).isEmpty();
		assertThat(checkpointRepository.findById(8)).isPresent()
				.get()
				.extracting(IngestionCheckpoint::getCompletedUntil)
				.isEqualTo(LocalDate.of(2026, 12, 14));
		assertThat(checkpointRepository.findById(4)).isPresent()
				.get()
				.extracting(IngestionCheckpoint::getCompletedUntil)
				.isEqualTo(LocalDate.of(2026, 12, 14));
	}
}
