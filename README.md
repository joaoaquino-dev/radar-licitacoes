# Radar de Licitações

[![CI](https://github.com/joaoaquino-dev/radar-licitacoes/actions/workflows/ci.yml/badge.svg)](https://github.com/joaoaquino-dev/radar-licitacoes/actions/workflows/ci.yml)

Serviço back-end em Java 21 e Spring Boot que monitora licitações públicas brasileiras diretamente da API oficial do PNCP (Portal Nacional de Contratações Públicas), armazena os editais de forma idempotente no PostgreSQL e oferece busca e alertas por e-mail para pequenos fornecedores.

## Arquitetura

```mermaid
flowchart LR
    PNCP[API Pública do PNCP] --> Ingestion[Ingestão idempotente + checkpoint]
    Ingestion --> DB[(PostgreSQL 17)]
    DB --> Search[API de busca com tsvector e pg_trgm]
    DB --> Queue[Fila de alertas com SKIP LOCKED]
    Queue --> Mail[Envio de e-mail]
```

Decisões arquiteturais registradas em [docs/adr/](docs/adr/).

## Stack

- **Java 21** e **Spring Boot 4.2** (WebMVC, Data JPA, Validation, Actuator)
- **PostgreSQL 17** com migrações versionadas via **Flyway** (`ddl-auto=validate`)
- **Testcontainers** para testes de integração em Postgres real (sem H2)
- **GitHub Actions** executando `./mvnw -B verify` a cada PR e push na `main`

## Estrutura do projeto

```text
src/main/java/dev/aquino/radar/
  ingestion/   # Cliente HTTP do PNCP, rate limit, retry, upsert e checkpoint
  search/      # Busca textual e filtros (Fase 2)
  alert/       # Perfis de alerta e fila transacional com SKIP LOCKED (Fase 3)
  auth/        # Autenticação JWT (Fase 3)

src/main/resources/db/migration/
  V1__baseline.sql
  ...

docs/
  PLANO.md        # Escopo e critérios de aceite por fase
  ENTENDENDO.md   # Guia vivo da arquitetura e glossário
  adr/            # Architecture Decision Records
```

## Como rodar localmente

Pré-requisitos: Java 21 e Docker.

1. Suba o PostgreSQL local:
   ```bash
   docker compose up -d
   ```
2. Execute a aplicação:
   ```bash
   ./mvnw spring-boot:run
   ```
   No Windows PowerShell: `.\mvnw.cmd spring-boot:run`.

## Como rodar os testes

Os testes de integração sobem um container PostgreSQL real via Testcontainers, portanto o Docker precisa estar em execução. Os testes nunca chamam a API real do PNCP; usam fixtures gravados em `src/test/resources/fixtures/`.

```bash
./mvnw verify
```

## Roadmap

- [x] **Fase 0:** base Spring Boot 4.2, PostgreSQL via Docker Compose, Flyway, Testcontainers e CI
- [ ] **Fase 1:** ingestão idempotente do PNCP (cliente HTTP, checkpoint, upsert e expurgo por retenção)
- [ ] **Fase 2:** busca textual em português (`tsvector` + `pg_trgm`), filtros e API REST com `ProblemDetail`
- [ ] **Fase 3:** autenticação JWT, perfis de alerta e fila transacional no Postgres com `FOR UPDATE SKIP LOCKED`
- [ ] **Fase 4:** interface web mínima em React/Vite

## Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).
