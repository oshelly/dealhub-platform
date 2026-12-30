# DealHub Platform

DealHub platform built with Java 21, Spring Boot, PostgreSQL, Redis, and Kafka.

- **Design (intended):** [DESIGN.md](DESIGN.md)
- **Architecture (implemented code map):** `ARCHITECTURE.md` (created with the first implemented slice)

## Modules

| Module | Purpose |
|---|---|
| `logs-observability` | Reusable starter for correlation IDs (`TID`, `SID`), MDC propagation, and structured JSON logging. |
| `core-service` | Main payment and ledger application. |

## Quick Start

```bash
docker compose up -d
mvn.cmd -pl core-service spring-boot:run
mvn.cmd test
```

## Live Local URLs

| Resource | URL |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |
| Prometheus metrics | http://localhost:8080/actuator/prometheus |

## Infrastructure Ports

| Service | Port |
|---|---|
| PostgreSQL | 5432 |
| Redis | 6379 |
| Kafka | 9092 |

## REST API Reference

| Method | Path | Required Headers | Success Codes | Error Codes |
|---|---|---|---|---|
| _None implemented yet_ | | | | |

Actuator endpoints are listed under Live Local URLs.

## Testing

- **Manual:** open `api-tests.http` in the IntelliJ HTTP Client and run the requests against a locally running service.
- **Automated:** `mvn.cmd test` runs the unit tests and the Testcontainers integration suite.

## Error Responses

All errors use RFC-7807 `application/problem+json` with `errorCode`, `tid`, a specific `detail`, and an `errors` map (`field -> reason`). Example:

```json
{
  "status": 400,
  "title": "Validation failed",
  "detail": "amount: must be greater than 0",
  "errorCode": "VALIDATION_FAILED",
  "tid": "<correlation id>",
  "errors": { "amount": "must be greater than 0" }
}
```
