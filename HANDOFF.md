# Handoff entre IAs
Entradas mais recentes no topo. Formato: `### AAAA-MM-DD HH:MM, [IA]` com Feito / Arquivos / Próximo passo.

### 2026-12-14 08:38, Gemini
- **Feito:** Fase 1 (parte 1) concluída na branch `feat/ingestao-pncp` com TDD: migration `V2__create_ingestion_tables.sql`, cliente HTTP PNCP (`PncpClient`, `HttpPncpClient`, `RequestRateLimiter`) com tratamento de 204, retry exponencial em 5xx/timeout e rate limit configurável; persistência idempotente via upsert condicional em `procurement` e checkpoint transacional por página em `ingestion_checkpoint`; `IngestionService`, `IngestionScheduler` (desligado por padrão), ADR 0002 e atualização do `docs/ENTENDENDO.md`. `./mvnw verify` verde (12/12 testes, incluindo Testcontainers com Postgres real).
- **Arquivos:** `src/main/java/dev/aquino/radar/ingestion/*`, `src/main/resources/db/migration/V2__create_ingestion_tables.sql`, `src/main/resources/application.properties`, `src/main/java/dev/aquino/radar/RadarLicitacoesApplication.java`, `src/test/java/dev/aquino/radar/ingestion/*`, `src/test/java/dev/aquino/radar/TestcontainersConfiguration.java`, `docs/adr/0002-ingestao-pncp-e-fuso-horario.md`, `docs/ENTENDENDO.md`.
- **Próximo passo:** revisão do João na branch `feat/ingestao-pncp` (sem push ainda). Depois, tarefa seguinte da Fase 1: expurgo agendado por janela de retenção (`retentionDays`).

### 2026-12-14, Claude
- **Feito:** base gerada pelo Spring Initializr (Java 21, Boot 4.2.0), docs, CI, docker-compose, fixture real do PNCP, migration V1 (pg_trgm).
- **Arquivos:** tudo (commit inicial).
- **Próximo passo:** Fase 1 de `docs/PLANO.md` (cliente PNCP + ingestão idempotente), começando pelo plano para aprovação do João.
