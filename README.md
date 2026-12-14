# Radar de Licitações
Monitor de licitações públicas brasileiras (API do PNCP) com busca e alertas por e-mail. Em construção, veja `docs/PLANO.md`.

## Rodar
```
docker compose up -d
./mvnw spring-boot:run
```
## Testar
```
./mvnw verify   # precisa do Docker ligado (Testcontainers)
```
