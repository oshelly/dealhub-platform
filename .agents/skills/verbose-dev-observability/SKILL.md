---
name: verbose-dev-observability
description: Requires verbose local development logging (DEBUG/TRACE levels, HttpDebugLoggingFilter, step-by-step debug checkpoints in services and consumers) so every request can be followed end to end by TID without leaking secrets.
---

# Verbose Dev Observability

Apply these rules whenever adding or changing logging configuration, HTTP entry points, services, or Kafka consumers. They extend `observability-mdc/SKILL.md`, which owns `TID`/`SID` correlation and dynamic tags.

## 1. Verbose Local Logging Levels
`core-service/src/main/resources/application.yml` MUST define, for local development:
```yaml
logging:
  level:
    com.platform.core: DEBUG
    org.hibernate.SQL: DEBUG
    org.hibernate.orm.jdbc.bind: TRACE
    org.springframework.jdbc.core.JdbcTemplate: DEBUG
    org.springframework.jdbc.core.StatementCreatorUtils: TRACE
```
- Production profiles override these levels to `INFO` or `WARN`; never ship DEBUG/TRACE bind logging to production because it exposes parameter values.

## 2. `HttpDebugLoggingFilter`
- A lightweight `OncePerRequestFilter` in `com.platform.core.api`, ordered after `CorrelationFilter` so `TID` and `SID` are already in the MDC.
- Active only when `com.platform.core` is at `DEBUG`; otherwise it must be a pure pass-through (no body caching).
- Logs at DEBUG: incoming method, URI, `Idempotency-Key`, and request body; outgoing status and response body.
- Redact sensitive JSON fields (`password`, `secret`, `token`, `authorization`, `apiKey`, card data), truncate large bodies, and skip `/actuator`, `/swagger-ui`, and `/v3/api-docs`.
- Always deliver the original response body to the client (`copyBodyToResponse`).

## 3. Step-by-Step Debug Checkpoints
Every core service and Kafka consumer MUST emit informative `log.debug(...)` checkpoints that make a request traceable by `TID`:
- **Inputs:** the business identifiers and bounded parameters received (for example account id, currency, amount).
- **Query outcomes:** what a repository or cache lookup returned (found, absent, count, version).
- **Gate decisions:** idempotency replay vs. new, rate-limit or quota allowed vs. rejected, circuit breaker state, with the reason.
- **State transitions:** `from -> to` for entities and events, including the ledger entries written.
- Use parameterized messages (`log.debug("Transfer {} -> {}", from, to)`); guard only expensive argument construction with `isDebugEnabled()`.
- Never log secrets, credentials, tokens, full card or account numbers, or raw personal data.

## 4. Verification
- Test the filter: logs method, URI, `Idempotency-Key`, bodies, status with `TID`/`SID`; is silent when DEBUG is off; redacts and truncates; still returns the body.
- Keep `mvn.cmd test` GREEN after any logging change.
