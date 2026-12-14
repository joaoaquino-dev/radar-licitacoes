# Entendendo o sistema (guia do João)
Documento vivo. A IA atualiza ao fim de cada tarefa. Serve para você explicar o projeto sem consultar o código.

## Em uma frase
O sistema copia as licitações publicadas no PNCP (portal do governo) para o nosso banco, deixa o usuário buscar nelas e avisa por e-mail quando sai um edital do interesse dele.

## Fluxo de ponta a ponta
PNCP (API pública) -> ingestão (copia e deduplica) -> Postgres -> busca (API) -> alertas (fila) -> e-mail.
(Será detalhado conforme cada fase for implementada.)

## Glossário
- **PNCP**: Portal Nacional de Contratações Públicas, onde órgãos publicam licitações.
- **Edital / contratação**: um processo de compra pública. Chave única: `numeroControlePNCP`.
- **Modalidade**: tipo de licitação (ex.: pregão eletrônico = 6).
- **Idempotente**: rodar duas vezes dá o mesmo resultado que rodar uma (não duplica).
- **Checkpoint**: marca de até onde a ingestão já foi, para retomar após falha.
- **Backoff / jitter**: esperar cada vez mais (e com um pouco de aleatoriedade) entre tentativas.
- **SKIP LOCKED**: no Postgres, faz o worker pular linhas que outro já pegou, então dois workers não pegam o mesmo item.
- **Dead-letter**: onde vão os itens que falharam várias vezes, para reenvio manual.
- **Fixture**: resposta real salva, usada nos testes no lugar da API de verdade.

## Mapa do código
Preenchido pela IA a cada tarefa: pacote, classe, o que faz, em uma linha.

## Perguntas de entrevista (com resposta curta)
Preenchido a cada tarefa: "por que fila no Postgres e não RabbitMQ?", "como garante que não duplica?", etc.

## Registro por tarefa
Formato: data, tarefa, o que mudou e por quê, o que pode quebrar, como testar.
