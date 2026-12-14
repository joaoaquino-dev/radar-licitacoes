# Radar de Licitações: contexto para agentes de IA
Monitor de licitações públicas (API oficial do PNCP) com busca e alertas por e-mail para pequenos fornecedores. Projeto de portfólio do João Aquino, feito para produção. Plano e critérios de aceite em `docs/PLANO.md`.

## Stack e comandos
- Java 21, Spring Boot 4.2, Maven wrapper, PostgreSQL 17, Flyway, Testcontainers.
- `docker compose up -d` (Postgres local) · `./mvnw verify` (build + testes) · `./mvnw spring-boot:run`
- Pacotes por domínio em `dev.aquino.radar`: `ingestion`, `search`, `alert`, `auth`.

## Como trabalhamos (IA escreve, o João decide e revisa)
O João não digita o código, mas é dono dele. Ele define spec e critérios de aceite, aprova o plano e só faz merge do que consegue explicar. Por tarefa (1 tarefa = 1 branch = 1 PR):
1. Leia a fase em `docs/PLANO.md` e proponha um plano curto (arquivos, decisões, riscos). **Pare e espere a aprovação do João.**
2. Escreva primeiro os testes que falham (skill `tdd`), com Testcontainers e os fixtures reais de `src/test/resources/fixtures/`.
3. Implemente o mínimo para passar. Sem refatoração fora do escopo.
4. Explique o diff em até 5 linhas (o que mudou, por quê, o que pode quebrar) e liste o que o João deve conferir.
5. Atualize `docs/ENTENDENDO.md`: mapa do código, glossário, 2 a 3 perguntas de entrevista com resposta curta e o registro da tarefa. Escreva para um iniciante, sem jargão solto. Se o João pedir, explique qualquer trecho passo a passo.
6. Decisão relevante vira ADR curto em `docs/adr/`. Commit em português (Conventional Commits), seguindo a skill `git-portfolio-flow` quando existir.

## Regras duras
1. Todo schema vai em migração Flyway versionada. Proibido `ddl-auto` diferente de `validate`.
2. Nenhuma feature sem teste de integração em Postgres real (Testcontainers). Nada de H2.
3. Consumo da fila usa `SELECT ... FOR UPDATE SKIP LOCKED`, com teste de concorrência provando que dois workers não duplicam alerta.
4. API usa DTOs e `ProblemDetail` (RFC 7807). Nunca expor entidade JPA nem stack trace.
5. Sem dependência nova sem aprovação do João. Sem secrets em código, docs ou HANDOFF.
6. Os testes nunca chamam o PNCP de verdade: usam fixtures. A integração fica atrás de uma interface (adaptador).
7. Código em inglês: classes, métodos, variáveis, tabelas e colunas (ex.: `Procurement`, `IngestionService`, `procurement`). Documentação, commits e comentários em português. Nomes do JSON do PNCP (ex.: `numeroControlePNCP`) só aparecem nos DTOs de entrada e são convertidos ali.
8. Sem push, PR, deploy ou migration em ambiente real sem pedido do João.

## Fatos da API do PNCP (verificados em 2026-12-14)
- Base: `https://pncp.gov.br/api/consulta/v1`, endpoint `/contratacoes/publicacao` (público, sem autenticação). Swagger em `/api/consulta/v3/api-docs`.
- Parâmetros: `dataInicial`, `dataFinal` (AAAAMMDD), `codigoModalidadeContratacao`, `pagina`, `tamanhoPagina`.
- Resposta: `{data[], totalRegistros, totalPaginas, numeroPagina, paginasRestantes, empty}`. Chave natural: `numeroControlePNCP`.
- **Sem resultado, a API responde HTTP 204 com corpo vazio** (não JSON). O cliente precisa tratar isso.
- Não há limite de requisições documentado nos headers: o cliente deve ter rate limit e retry próprios.

## Protocolo Multi-IA
Ao iniciar, leia o topo do `HANDOFF.md` e o `C:\dev\AGENTS.md`. Ao encerrar, registre entrada no topo do `HANDOFF.md` (data/hora, IA, feito, arquivos, próximo passo).
