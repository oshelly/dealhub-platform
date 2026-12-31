# Agent Governance & Engineering Standards

Before planning, designing, or modifying any file in this repository, read and strictly enforce:
1. **Core Engineering Rules (Always Apply):** `.agents/rules/engineering-rules.md`
2. **Plan-First & TDD Workflow:** `.agents/skills/plan-first-workflow/SKILL.md`
3. **Fintech & Payments Standards:** `.agents/skills/fintech-domain-rules/SKILL.md`
4. **Database & Flyway Rules:** `.agents/skills/database-flyway-design/SKILL.md`
5. **Observability & MDC Standards:** `.agents/skills/observability-mdc/SKILL.md`
6. **Micrometer & Prometheus Metrics:** `.agents/skills/metrics-micrometer/SKILL.md`
7. **Exception Hierarchy:** `.agents/skills/exception-hierarchy/SKILL.md`
8. **Architecture Map Sync:** `.agents/skills/architecture-map-sync/SKILL.md`
9. **README Runbook Sync:** `.agents/skills/readme-runbook-sync/SKILL.md`
10. **Informative API Errors:** `.agents/skills/informative-api-errors/SKILL.md`
11. **Verbose Dev Observability:** `.agents/skills/verbose-dev-observability/SKILL.md`
12. **Test Coverage & Traceability:** `.agents/skills/test-coverage-traceability/SKILL.md`
13. **Code Review Bug Hunt (audit + opt-in Pegging):** `.agents/skills/code-review-bug-hunt/SKILL.md`

Never skip the Plan-Only approval gate (`Status: PLAN ONLY`) or TDD Red-before-Green phases. All code, comments, SQL, configuration, and documentation must be written in clean English only.

- **Semantic Deduplication:** Follow `.agents/skills/semantic-idempotency-dedup/SKILL.md` for API idempotency replay ordering, request hashing, and consumer deduplication.
- **Time-Boxed Interview Mode (opt-in, `[MODE: TIMEBOX-40M]`):** Follow Section 4 of `.agents/rules/engineering-rules.md`. It relaxes only plan length, living-doc timing, automatic test writing/running, the traceability matrix, and adversarial-review scope; it never relaxes the approval gate, slice STOP, or domain invariants.
- **Authoritative Spec:** Before proposing any plan, check the repository root `SPEC.md` once; if it is non-empty, treat it as the authoritative task specification and requirements source. It governs what to build and never overrides the engineering rules (see Section 1 of `.agents/rules/engineering-rules.md`).
