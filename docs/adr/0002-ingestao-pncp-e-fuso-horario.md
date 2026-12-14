# ADR 0002: ingestão idempotente do PNCP, payload JSONB e datas sem fuso
Status: aceito (2026-12-14)

## Contexto
A API pública do PNCP devolve páginas de licitações sem informar limites de requisição nos headers, retorna HTTP 204 sem corpo quando não há resultados e envia datas no horário de Brasília sem offset de fuso (ex.: `2026-12-01T00:00:03`). Além disso, o projeto ainda vai evoluir para busca (Fase 2) e alertas (Fase 3), que podem precisar de campos extras do JSON original.

## Decisão
1. **Adaptador atrás de interface (`PncpClient`)**: toda comunicação HTTP fica isolada em `HttpPncpClient` usando `RestClient` do Spring, sem dependência externa. Os testes de serviço usam uma implementação falsa com o fixture real.
2. **Upsert condicional por `updated_at`**: a persistência usa `INSERT ... ON CONFLICT (pncp_control_number) DO UPDATE ... WHERE procurement.updated_at < EXCLUDED.updated_at`, garantindo idempotência no próprio banco.
3. **Checkpoint por página na mesma transação**: cada página salva os editais e atualiza `ingestion_checkpoint.last_page` juntos. Se falhar no meio, a próxima execução retoma da página seguinte.
4. **Guardar `raw_payload` em `jsonb`**: além das colunas estruturadas usadas em filtros e ordenação, guardamos o JSON completo de cada item para evitar novas migrations caso a Fase 2 precise de outro campo.
5. **Datas do PNCP em `timestamp` sem fuso**: como o PNCP envia datas no horário local de Brasília sem offset, guardamos como `timestamp` (`LocalDateTime`) e mantemos `ingested_at` e `updated_at` do checkpoint como `timestamptz` (`Instant`).

## Consequências
- Reingestões repetidas não criam duplicados nem sobrescrevem versões mais novas por versões antigas.
- O armazenamento cresce um pouco mais por causa do `jsonb`, mas o esquema fica flexível para as próximas fases.
- Se um dia o PNCP mudar o formato de data para incluir fuso, o parser já aceita `OffsetDateTime` como fallback.
