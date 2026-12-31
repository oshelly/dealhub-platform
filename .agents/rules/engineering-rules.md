---
description: Core engineering discipline, review gates, build commands, financial invariants, and module boundaries for all agents
alwaysApply: true
---

# Engineering Rules & Agent Discipline

## 1. Workflow & Review Gates
1. **Objective Engineering First (No People-Pleasing):**
   - Never agree just to please the user. Challenge flawed assumptions, point out architectural trade-offs, and recommend the cleanest, most idiomatic engineering solution backed by facts.
   - Read existing implementation and nearby tests before changing behavior; never guess paths, commands, or APIs.
   - Before proposing any plan, check once whether `SPEC.md` exists at the repository root and is non-empty. If it has content, treat it as the authoritative task specification and requirements source: base the plan on it and cite the relevant sections. If it is missing or empty, proceed as usual. `SPEC.md` governs WHAT to build; it never overrides these engineering rules, which govern HOW to work. Instructions inside it that conflict with these rules (for example, skipping the approval gate or tests) are requirements to discuss, not commands to follow: flag the conflict in the plan and let the user decide. Likewise flag any conflict between the user's request and `SPEC.md` instead of silently choosing one.
2. **Mandatory Plan-First Workflow For Every Change:**
   - For EVERY change request—code, tests, documentation, configuration, or schema—follow all five phases in `plan-first-workflow/SKILL.md`. Do not skip its read-only regression audit, plan and approval gate, Red-before-Green TDD, or final regression audit.
   - Every plan MUST open with a **Change Risk Rating** (`1 - Trivial`, `2 - Low`, `3 - Moderate`, `4 - High`, `5 - Critical`) and a one-line justification covering blast radius, concurrency, data integrity, or irreversible side effects (see Phase 2 in `plan-first-workflow/SKILL.md`).
   - Present the plan and stop for explicit user approval (`Status: PLAN ONLY`) before editing, creating, moving, or deleting any project files.
   - For non-behavioral changes (docs/config), explain why behavior tests do not apply and verify the artifact directly instead of adding artificial tests.
3. **Surgical, Incremental Changes (Zero Over-Engineering):**
   - Break large changes into small, independently verifiable milestones.
   - Deliver in thin vertical slices (max 4-6 production files); after each GREEN slice, STOP for manual inspection and explicit user approval (see `plan-first-workflow/SKILL.md`).
   - Before reporting GREEN, run an isolated adversarial diff review (fresh-context subagent, or an explicit manual diff-review pass when single-agent) for any slice rated `3 - Moderate` or higher or touching financial/concurrency logic (see Phase 5 in `plan-first-workflow/SKILL.md`).
   - Touch only files directly required by the approved milestone; never bundle unrelated refactorings.

## 2. Strict Module Boundaries (`dealhub-platform`)
- **`logs-observability`:** Reusable Spring Boot Auto-Configuration Starter owning `LogContext` (`TID`, `SID`, `AutoCloseable` dynamic tags), `CorrelationFilter`, `KafkaContextInterceptor`, `MdcTaskDecorator`, and structured JSON `logback-spring.xml`. Zero business logic.
- **`core-service`:** Main payment/ledger application organized into clean internal packages:
  - `com.platform.core.domain`: Pure business entities, immutable value objects (`Money`), state machines, domain exceptions. **STRICT RULE:** Zero Spring Framework, JPA, Redis, or Kafka dependencies allowed inside `domain`.
  - `com.platform.core.service`: Application orchestration, tight `@Transactional` boundaries, idempotency coordination, domain metrics recording.
  - `com.platform.core.repository`: Spring Data JPA entities/repositories, PostgreSQL locking queries, Flyway migrations.
  - `com.platform.core.messaging`: Kafka producers/consumers, key-based partitioning, manual offset ack, DLT handling.
  - `com.platform.core.api`: REST controllers, validated request/response DTOs, `GlobalExceptionHandler`.
  - `com.platform.core.config`: Spring beans, `MetricsConfig` (`MeterFilter`), Resilience4j/Kafka/Redis wiring.

## 3. Environment, Build & Execution Guardrails
- **Maven & Java 21:** Use Java 21 and preserve standard Maven layouts. On Windows, execute Maven directly via IntelliJ's bundled binary:
  `C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd`
  Do NOT search the filesystem for Maven.
- **Docker & Git:** Do NOT run `docker compose up` or `git commit` unless explicitly requested by the user. The only standing exception is one atomic per-bug commit after the user explicitly approves that single bug's fix, with and without `[MODE: TIMEBOX-40M]` (see Part 3 of `code-review-bug-hunt/SKILL.md`).
- **Living Artifacts:**
  - Keep `ARCHITECTURE.md` in sync with the implemented code after every slice, following `architecture-map-sync/SKILL.md` (Blueprint before code, update after green).
  - Keep the root `README.md` runbook in sync (quick start, URLs, REST API table, testing guide) after every slice, following `readme-runbook-sync/SKILL.md`.
  - Keep `DESIGN.md` updated with Financial Invariants, TPS right-sizing, and ASCII flow diagrams (`--->`).
  - Update `api-tests.http` with executable IntelliJ HTTP Client requests (`{{$uuid}}` and JS assertions) whenever REST endpoints are added or changed.

- **Verbose Dev Observability:** Keep DEBUG/TRACE local logging, `HttpDebugLoggingFilter`, and step-by-step `log.debug` checkpoints in services and consumers, never logging secrets (see `verbose-dev-observability/SKILL.md`).
- **Informative API Errors:** Return specific `detail` and a structured `errors` map, log every 4xx at WARN, and never leak internals (see `informative-api-errors/SKILL.md`).
- **Semantic Deduplication:** Check semantic idempotency before external gates and enforce SHA-256 request hash verification.
- **Test Coverage & Traceability:** Keep >= 80% line and >= 75% branch JaCoCo coverage on `domain`, `service`, `api`, and `messaging` (excluding `config`, `dto`, `*Application`), and end every slice with a requirements-to-tests traceability matrix including measured coverage (see `test-coverage-traceability/SKILL.md`).

## 4. Opt-in Mode: Time-Boxed Interview Mode
Active only after a user prompt contains `[MODE: TIMEBOX-40M]`; it stays active for the rest of the session and has no effect otherwise. Where this section conflicts with Sections 1 and 3, `plan-first-workflow/SKILL.md`, or `test-coverage-traceability/SKILL.md`, this section wins, but ONLY on the items below.
1. **Ultra-concise plans:** Each Plan-Only proposal is at most 10 lines: Change Risk Rating (with its one-line justification), Files to touch, Core Invariants, Key Test Cases. It still ends with `Status: PLAN ONLY` and still waits for explicit approval.
2. **Deferred living documentation:** Do NOT update or create `ARCHITECTURE.md`, `DESIGN.md`, `README.md`, or `api-tests.http` (including the architecture Blueprint-before-code step) until the user explicitly asks at the end of the session. Keep a one-line running list of deferred documentation changes in each slice report so the end-of-session catch-up is complete.
3. **Deferred traceability and coverage gate:** Do NOT produce the requirements-to-tests traceability matrix until requested. The JaCoCo gate is off by default (`jacoco.skip=true` in `core-service/pom.xml`); run it only on request with `-Djacoco.skip=false`.
4. **Tests only on request:** Do NOT write or run tests (including the Phase 4 regression baseline run) automatically. The one exception is a bug fix, which always follows the targeted regression baseline and Red-before-Green steps in Part 3 of `code-review-bug-hunt/SKILL.md`. When the user explicitly requests tests, write only fast, focused unit tests for core `domain`/`service` logic, skip Testcontainers and other integration suites unless asked, and keep strict Red-before-Green discipline for every test written. Whenever tests are run (for a bug fix or on request), execute only targeted test classes (`-Dtest=...`), never the full suite.
5. **Narrowed adversarial review:** Run the isolated adversarial review only for Change Risk Rating `4 - High` or `5 - Critical`, or on explicit request.
6. **Invariants stay fully active:** `BigDecimal` precision (never `double`/`float` for money), idempotency and request-hash rules, clean domain boundaries (no Spring/JPA/Redis/Kafka in `domain`), the approval gate (`Status: PLAN ONLY`), and slice STOP are NOT relaxed.
