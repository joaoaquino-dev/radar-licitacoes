# Plano por fases (cada fase termina com deploy)
Ritmo estimado: 6 a 10 h por semana. Cada fase é uma ou mais tarefas (1 PR cada).

## Fase 1: ingestão idempotente
Objetivo: copiar contratações do PNCP para o Postgres sem duplicar e sem perder.
Critérios de aceite:
- Cliente `PncpClient` (interface + implementação HTTP) com paginação completa, timeout, retry com backoff em 5xx e rate limit configurável.
- Resposta 204 (sem resultados) tratada como página vazia, sem erro.
- Persistência idempotente: rodar a mesma ingestão duas vezes não duplica (chave `numeroControlePNCP`), e atualiza se `dataAtualizacao` mudou.
- Checkpoint da última sincronização por modalidade; uma falha no meio retoma de onde parou.
- Janela de retenção configurável (60 a 90 dias) com expurgo agendado.
- Testes: fixture `pncp-contratacoes-pagina1.json`, página vazia (204), erro 5xx seguido de sucesso, reingestão sem duplicar.
- Deploy com a ingestão rodando de verdade e `/actuator/health` público.

## Fase 2: busca
- Busca textual em português (`tsvector`) e `pg_trgm`, índices GIN, filtros por UF, modalidade, faixa de valor e prazo.
- `GET /api/editais` paginado, DTOs, `ProblemDetail`, OpenAPI.
- Teste de integração que prova o uso do índice (EXPLAIN) em volume de teste.

## Fase 3: alertas
- Auth com Spring Security + JWT; usuário cria perfis de alerta (palavras, UF, valor).
- Job diário gera alertas em uma tabela de fila (outbox); workers consomem com `SKIP LOCKED`.
- Retry com backoff e jitter, idempotência por (usuário, edital), dead-letter após N falhas, reenvio manual.
- Teste de concorrência: dois workers, zero alertas duplicados.

## Fase 4: front mínimo
- Busca, favoritos e perfis de alerta (React/Vite, fino). Detalhes definidos quando chegar aqui.

## Pronto para entrevista
README com arquitetura e diagrama da fila, ADRs, histórico de PRs pequenos, URL pública, e o João consegue abrir qualquer classe e explicar o SQL.
