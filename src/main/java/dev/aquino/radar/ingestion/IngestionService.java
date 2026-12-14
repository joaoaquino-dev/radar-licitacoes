package dev.aquino.radar.ingestion;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class IngestionService {

	private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

	private final PncpClient pncpClient;
	private final ProcurementRepository procurementRepository;
	private final IngestionCheckpointRepository checkpointRepository;
	private final PncpProperties pncpProperties;
	private final IngestionProperties ingestionProperties;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	public IngestionService(
			PncpClient pncpClient,
			ProcurementRepository procurementRepository,
			IngestionCheckpointRepository checkpointRepository,
			PncpProperties pncpProperties,
			IngestionProperties ingestionProperties,
			TransactionTemplate transactionTemplate,
			Clock clock
	) {
		this.pncpClient = pncpClient;
		this.procurementRepository = procurementRepository;
		this.checkpointRepository = checkpointRepository;
		this.pncpProperties = pncpProperties;
		this.ingestionProperties = ingestionProperties;
		this.transactionTemplate = transactionTemplate;
		this.clock = clock;
	}

	public void syncAll() {
		for (int modalityId : ingestionProperties.modalities()) {
			try {
				syncModality(modalityId);
			} catch (RuntimeException ex) {
				log.error("Falha na ingestão PNCP para a modalidade {}; seguindo para as próximas modalidades",
						modalityId, ex);
			}
		}
	}

	public void syncModality(int modalityId) {
		SyncPlan plan = buildSyncPlan(modalityId);
		log.info("Iniciando ingestão PNCP: modalidade={}, janela={}..{}, paginaInicial={}",
				modalityId, plan.windowStart(), plan.windowEnd(), plan.startPage());

		int page = plan.startPage();
		while (true) {
			PncpQuery query = new PncpQuery(
					plan.windowStart(),
					plan.windowEnd(),
					modalityId,
					page,
					pncpProperties.pageSize()
			);
			ProcurementPage response = pncpClient.fetchPage(query);

			if (response.empty() || response.items().isEmpty()) {
				markWindowCompleted(modalityId, plan.windowStart(), plan.windowEnd());
				log.info("Ingestão PNCP concluída sem mais resultados: modalidade={}, pagina={}", modalityId, page);
				return;
			}

			boolean isLastPage = page >= response.totalPages() || response.remainingPages() <= 0;
			int currentPage = page;
			transactionTemplate.executeWithoutResult(status -> {
				for (PncpProcurementDto item : response.items()) {
					procurementRepository.upsert(
							item.pncpControlNumber(),
							item.modalityId(),
							item.objectDescription(),
							item.agencyCnpj(),
							item.agencyName(),
							item.stateCode(),
							item.municipality(),
							item.statusId(),
							item.estimatedTotalValue(),
							item.publishedAt(),
							item.proposalOpeningAt(),
							item.proposalClosingAt(),
							item.updatedAt(),
							item.rawPayload()
					);
				}
				saveCheckpoint(modalityId, plan.windowStart(), plan.windowEnd(), currentPage, isLastPage);
			});

			if (isLastPage) {
				log.info("Ingestão PNCP finalizada: modalidade={}, totalPaginas={}", modalityId, currentPage);
				return;
			}
			page++;
		}
	}

	private SyncPlan buildSyncPlan(int modalityId) {
		LocalDate today = LocalDate.now(clock);
		Optional<IngestionCheckpoint> existing = checkpointRepository.findById(modalityId);

		if (existing.isPresent()) {
			IngestionCheckpoint checkpoint = existing.get();
			// Retoma uma janela interrompida no meio exatamente da próxima página
			if (checkpoint.getLastPage() > 0) {
				return new SyncPlan(checkpoint.getWindowStart(), checkpoint.getWindowEnd(), checkpoint.getLastPage() + 1);
			}
			// Sobreposição de 1 dia para capturar atualizações tardias na virada da data
			if (checkpoint.getCompletedUntil() != null) {
				LocalDate start = checkpoint.getCompletedUntil().minusDays(1);
				return new SyncPlan(start, today, 1);
			}
		}

		LocalDate initialStart = today.minusDays(ingestionProperties.retentionDays());
		return new SyncPlan(initialStart, today, 1);
	}

	private void markWindowCompleted(int modalityId, LocalDate windowStart, LocalDate windowEnd) {
		transactionTemplate.executeWithoutResult(status ->
				saveCheckpoint(modalityId, windowStart, windowEnd, 0, true));
	}

	private void saveCheckpoint(
			int modalityId,
			LocalDate windowStart,
			LocalDate windowEnd,
			int page,
			boolean completed
	) {
		Instant now = Instant.now(clock);
		IngestionCheckpoint checkpoint = checkpointRepository.findById(modalityId)
				.orElseGet(() -> new IngestionCheckpoint(modalityId, windowStart, windowEnd, 0, null, now));

		if (completed) {
			checkpoint.markWindowCompleted(windowStart, windowEnd, now);
		} else {
			checkpoint.markPageCompleted(windowStart, windowEnd, page, now);
		}
		checkpointRepository.save(checkpoint);
	}

	private record SyncPlan(LocalDate windowStart, LocalDate windowEnd, int startPage) {
	}
}
