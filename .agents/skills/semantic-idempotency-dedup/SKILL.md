---
name: semantic-idempotency-dedup
description: Enforce semantic business deduplication on mutating HTTP endpoints and idempotent message deduplication on async consumers.
---

# Semantic Idempotency & Deduplication Rules

1. **Semantic API Deduplication (Before External Gates):**
   - Check Idempotency-Key replay in PostgreSQL **before** executing rate-limit or daily-quota checks (e.g., Redis Lua). A retry of an already-completed operation must return 200 OK with the stored outcome, never a false-positive limit rejection.
   - Store a canonical SHA-256 request_hash alongside the idempotency record (UNIQUE (scope_id, idempotency_key)):
     - Same key + same request_hash -> return 200 OK with stored response (zero side effects).
     - Same key + different request_hash -> throw ConflictException (409 CONFLICT, IDEMPOTENCY_KEY_REUSED).
     - Concurrent duplicate requests -> rely on INSERT ... ON CONFLICT DO NOTHING so only one request executes while the concurrent twin waits and replays.
2. **Natural Entity Idempotency:**
   - For entity creation (e.g., onboarding/wallets), enforce a database UNIQUE constraint on the natural business key (customer_id, currency) while decoupling the internal surrogate UUID primary key. Repeated creation requests return the existing entity (200 OK).
3. **Consumer Deduplication (At-Least-Once Delivery):**
   - Deduplicate Kafka messages inside the same local PostgreSQL transaction as the business state transition, either via an atomic state guard (UPDATE ... WHERE id = ? AND status = 'PENDING') or a processed_events(event_id PK) table.
