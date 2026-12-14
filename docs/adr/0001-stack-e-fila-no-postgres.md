# ADR 0001: stack e fila de alertas no Postgres
Status: aceito (2026-12-14)

## Contexto
Projeto solo, ~8 h por semana, hospedagem gratuita ou barata, precisa de fila para disparar alertas com retry.

## Decisão
Java 21 + Spring Boot, PostgreSQL, Flyway, Testcontainers. A fila de alertas é uma tabela no próprio Postgres consumida com `FOR UPDATE SKIP LOCKED`, sem RabbitMQ ou Kafka.

## Consequências
- Menos infraestrutura para operar e pagar; a fila fica transacional com os dados.
- Vazão menor que um broker dedicado, aceitável para o volume do projeto.
- Se o volume crescer, a interface de fila permite trocar por um broker.
