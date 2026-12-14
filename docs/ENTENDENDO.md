# Entendendo o sistema (guia do João)
Documento vivo. A IA atualiza ao fim de cada tarefa. Serve para você explicar o projeto sem consultar o código.

## Em uma frase
O sistema copia as licitações publicadas no PNCP (portal do governo) para o nosso banco, deixa o usuário buscar nelas e avisa por e-mail quando sai um edital do interesse dele.

## Fluxo de ponta a ponta
PNCP (API pública) -> `HttpPncpClient` (busca página com rate limit e retry) -> `IngestionService` (controla janela e páginas) -> Postgres (`procurement` via upsert + `ingestion_checkpoint` na mesma transação) -> busca (Fase 2) -> alertas (Fase 3) -> e-mail.

## Glossário
- **PNCP**: Portal Nacional de Contratações Públicas, onde órgãos publicam licitações.
- **Edital / contratação (`Procurement`)**: um processo de compra pública. Chave única: `numeroControlePNCP` (no banco: `pncp_control_number`).
- **Modalidade**: tipo de licitação (ex.: Pregão Eletrônico = 6, Dispensa = 8, Concorrência Eletrônica = 4).
- **Idempotente**: rodar duas vezes dá o mesmo resultado que rodar uma (não duplica).
- **Upsert**: comando SQL (`INSERT ... ON CONFLICT DO UPDATE`) que insere se for novo ou atualiza se já existir.
- **Checkpoint**: marcador de página salvo no banco que diz até onde a ingestão foi, para retomar após uma queda.
- **Backoff / jitter**: esperar cada vez mais (1s, 2s, 4s...) com um pequeno tempo aleatório entre tentativas quando o servidor falha.
- **Rate limit**: pausa mínima entre chamadas (ex.: 500 ms) para não sobrecarregar a API do governo.
- **Interface / Adaptador**: contrato (`PncpClient`) que separa a regra de negócio da forma como buscamos os dados. Em produção usa HTTP; nos testes usa um cliente falso com arquivo local.
- **JSONB**: tipo de coluna do Postgres que guarda JSON em formato binário otimizado, permitindo ler campos extras depois sem alterar a tabela.
- **SKIP LOCKED**: no Postgres, faz o worker pular linhas que outro já pegou, então dois workers não pegam o mesmo item.
- **Dead-letter**: onde vão os itens que falharam várias vezes, para reenvio manual.
- **Fixture**: resposta real salva, usada nos testes no lugar da API de verdade.

## Mapa do código
Pacote `dev.aquino.radar.ingestion`:
- `PncpClient`: interface (contrato) que define como buscar uma página de licitações.
- `HttpPncpClient`: implementação real que chama a API do PNCP por HTTP, trata 204 vazio, faz retry em erro 5xx e converte o JSON do governo para o nosso DTO.
- `RequestRateLimiter`: garante um intervalo mínimo entre duas chamadas seguidas ao PNCP.
- `PncpQuery`, `ProcurementPage`, `PncpProcurementDto`: records (objetos imutáveis) para enviar os filtros da busca e receber os dados já traduzidos para inglês.
- `PncpClientException`: exceção própria para erros de comunicação ou status HTTP inválidos do PNCP.
- `PncpProperties` e `IngestionProperties`: leem as configurações do `application.properties` (URL, timeouts, retries, modalidades, dias de retenção).
- `Procurement` e `ProcurementRepository`: representam a tabela `procurement` e executam o upsert condicional (só atualiza se `updated_at` for mais novo).
- `IngestionCheckpoint` e `IngestionCheckpointRepository`: guardam no banco qual janela e qual página cada modalidade já terminou.
- `IngestionService`: maestro da ingestão; calcula o período, percorre as páginas, salva licitações e checkpoint na mesma transação.
- `IngestionScheduler`: agendador automático que chama o `IngestionService` de tempos em tempos (vem desligado por padrão).
- `IngestionConfiguration`: monta e conecta os beans (relógio em horário de Brasília, rate limiter e cliente HTTP com timeouts).

Migration:
- `V2__create_ingestion_tables.sql`: cria as tabelas `procurement` (com índice único em `pncp_control_number`) e `ingestion_checkpoint`.

## Perguntas de entrevista (com resposta curta)
1. **Como você garante que rodar a ingestão duas vezes não duplica licitações?**
   A tabela `procurement` tem uma restrição `UNIQUE` em `pncp_control_number` (chave natural do PNCP) e a gravação usa `INSERT ... ON CONFLICT DO UPDATE ... WHERE procurement.updated_at < EXCLUDED.updated_at`. Se já existir com a mesma data ou mais antiga, o banco ignora; se o governo atualizou o edital, ele sobrescreve.
2. **O que acontece se a aplicação cair no meio da página 50 de 1000?**
   Cada página é gravada na mesma transação que atualiza `ingestion_checkpoint.last_page`. Se cair na página 51, a página 50 já ficou confirmada no banco e, quando o robô voltar, ele lê o checkpoint e retoma direto da página 51, sem refazer tudo do zero.
3. **Como você testa a integração com a API do governo sem depender da internet?**
   A chamada HTTP fica atrás da interface `PncpClient`. Nos testes do cliente HTTP (`HttpPncpClientTest`), subo um servidor HTTP local do próprio JDK servindo um fixture real do PNCP para testar parse, 204 vazio, retry em 503 e erro 400. Nos testes do serviço (`IngestionServiceIntegrationTest`), injeto um `PncpClient` falso e testo a persistência e o checkpoint em um Postgres real com Testcontainers.

## Registro por tarefa
- **2026-12-14 — Fase 1 (parte 1): ingestão idempotente do PNCP (`feat/ingestao-pncp`)**
  - **O que mudou e por quê:** criadas a migration V2 (`procurement` e `ingestion_checkpoint`), o cliente HTTP do PNCP com tratamento de 204, retry com backoff e rate limit, o serviço de ingestão transacional com checkpoint e o agendador desligado por padrão. Tudo em inglês no código para seguir boas práticas de portfólio.
  - **O que pode quebrar:** o PNCP mudar o nome de algum campo do JSON ou enviar um campo obrigatório nulo que não apareceu no fixture inicial; se o volume por página for muito grande, pode exigir ajuste em `radar.pncp.page-size` e `min-request-interval`.
  - **Como testar:** rodar `./mvnw verify` com o Docker Desktop aberto (executa 12 testes, incluindo Postgres real via Testcontainers).
