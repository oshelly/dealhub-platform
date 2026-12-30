---
name: readme-runbook-sync
description: Creates and continuously maintains the root README.md runbook (overview, quick start, live local URLs, REST API reference, testing guide) whenever endpoints, configuration, or milestones change.
---

# README Runbook Sync

`README.md` at the repository root is the operational runbook for the **currently implemented** system. `DESIGN.md` holds the intended design and `ARCHITECTURE.md` holds the implemented code map; the README tells a new engineer how to run, call, and test what exists today. Never document planned endpoints as available.

## 1. Required Contents of `README.md`
1. **System Overview & Links.** A short description of the platform and its two modules (`logs-observability`, `core-service`), with links to `DESIGN.md` and `ARCHITECTURE.md`.
2. **Quick Start.** Exact commands, in this order:
   - `docker compose up -d`
   - `mvn.cmd -pl core-service spring-boot:run`
   - `mvn.cmd test`
3. **Live Local URLs & Infrastructure Ports.**
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - OpenAPI JSON: `http://localhost:8080/v3/api-docs`
   - Health: `http://localhost:8080/actuator/health`
   - Prometheus: `http://localhost:8080/actuator/prometheus`
   - Infrastructure: PostgreSQL `5432`, Redis `6379`, Kafka `9092`
4. **Current REST API Reference.** One table with the columns `Method`, `Path`, `Required Headers` (for example `Idempotency-Key`), `Success Codes`, and `Error Codes`. List only endpoints that exist in code. Error codes must match the `ErrorCode` values and HTTP statuses mapped by `GlobalExceptionHandler`.
5. **Manual & Automated Testing.**
   - Manual: `api-tests.http` run with the IntelliJ HTTP Client.
   - Automated: the unit and Testcontainers integration suite, run with `mvn.cmd test`.

## 2. Workflow Rules
1. **Create it if missing.** If `README.md` does not exist, create it with all five sections before finishing the current slice.
2. **Update after green.** After a slice's tests pass, update `README.md` whenever an endpoint, header, status code, port, URL, configuration property, or milestone changed. Do this before reporting the slice as complete.
3. **Verify against the code.** Re-read the controllers, `application.yml`, and `docker-compose.yml` before editing. Every URL, port, path, and status code in the README must be real.
4. **Keep it surgical.** Edit only the affected sections; do not reformat the whole file.
5. **No drift.** If the README and the code disagree, fix the README or flag the code as wrong. Never leave both.
6. **Stay consistent with the other living artifacts.** The API table must match `api-tests.http`, and the overview links must match `ARCHITECTURE.md` and `DESIGN.md`.
7. Clean technical English only. No secrets, credentials, customer data, or unbounded identifiers in examples.
