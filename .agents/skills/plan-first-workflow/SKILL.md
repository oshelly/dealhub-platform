---
name: plan-first-workflow
description: Mandatory collaborative workflow enforcing Plan-Discuss-Approve, regression safety checks, and strict TDD (tests before implementation) for every requested change.
---

# Plan-First & TDD Collaborative Workflow

For EVERY requested change, new feature, refactoring, or bugfix, follow this strict 5-phase lifecycle. NEVER skip phases or write production code prematurely.

## Phase 1: Requirement Analysis & Regression Audit (Read-Only)
1. **Understand Need & Requirement:** Analyze the business need and financial invariants objectively (challenge flawed assumptions; no people-pleasing).
2. **Inspect Code & Existing Test Coverage:** Read relevant production files AND inspect existing unit/integration tests covering the target area.
3. **Identify Regression Gaps:** Explicitly note whether existing behavior already has test coverage or if regression tests must be written first.

## Phase 2: Architectural & Test Plan Proposal (PLAN ONLY)
Present a structured technical plan that OPENS with the Change Risk Rating, followed by:
- **Change Risk Rating (1–5) — MANDATORY FIRST ITEM:** State exactly one of `1 - Trivial`, `2 - Low`, `3 - Moderate`, `4 - High`, `5 - Critical`, plus a one-line justification covering the dominant factor among blast radius, concurrency, data integrity, or irreversible side effects. A plan without this rating is incomplete. For ratings of `4 - High` or `5 - Critical`, also name the main mitigation (for example, a rollback path or a feature flag) in the same line.
- **Goal & Scope:** Affected module(s) (`logs-observability`, `core-service`) and packages (`api`, `service`, `domain`, `repository`, `messaging`).
- **Contract / Schema / Event Changes:** Exact REST endpoints, Kafka topics/payloads, or Flyway SQL schema plan (following `database-flyway-design/SKILL.md`).
- **Observability & Metrics Plan:** Exact `LogContext` tags and bounded-cardinality Micrometer metrics to add.
- **Regression & TDD Test Strategy:**
    - *Existing Behavior (Regression):* Tests to verify/add first so existing features cannot break.
    - *New Behavior (TDD):* Exact unit, integration, and concurrency test cases to write BEFORE production code.
- **Incremental Milestones:** Small, independently verifiable implementation steps.

End Phase 2 with: **"Status: PLAN ONLY — Waiting for your feedback, discussion, and explicit approval before writing any tests or code."**

## Phase 3: Interactive Discussion & Refinement
- Discuss the plan and test scenarios with the user, refine edge cases (concurrency, idempotency, partial failures), and wait for explicit approval.
- Do NOT create or modify files during this phase.

## Phase 4: Baseline Regression & TDD Red Phase (After Approval)
1. **Verify / Add Regression Baseline:** Run existing tests to confirm a clean **GREEN** baseline before any behavioral change.
2. **Write Failing TDD Tests (RED):** Write the new unit/integration tests covering the approved requirements and edge cases.
3. **Run Tests & Confirm Failure:** Execute Maven test command and verify the new tests fail for the expected reason (missing implementation).

## Phase 5: Incremental Implementation, Regression Audit & Verification (GREEN)
- Implement **one approved milestone at a time** with the minimal, cleanest production code needed to pass the TDD tests.
- After each milestone, run focused tests and confirm BOTH existing regression tests and new TDD tests pass (**GREEN**) before continuing.
- After the final milestone, run the full test suite (`mvn test` / `mvn verify`). Verify module boundaries, update `api-tests.http` if REST endpoints changed, and inspect the diff for unrelated edits.
- **Isolated Adversarial Review (before reporting GREEN):** Required for any slice whose approved Change Risk Rating is `3 - Moderate` or higher, OR that touches financial or concurrency logic (ledger, balances, `Money`, locking, idempotency, Kafka producers/consumers). The review MUST be isolated from the implementing context to avoid self-confirmation bias:
    - **Reviewer input (only):** the slice's `git diff` (use `git diff HEAD`, or `git add -N .` followed by `git diff` while the repo has no commits), the approved plan, and the applicable `SKILL.md` files. Do NOT share the implementation reasoning or the conversation.
    - **Multi-agent mode:** spawn a fresh-context subagent via the Agent tool with that input and the prompt: "Adversarially review this diff against the approved plan and skills. List every deviation, unplanned change, missed edge case, invariant violation, or untested path. Report findings only; do not edit files."
    - **Single-agent mode:** run the same prompt as an explicit manual diff-review pass, re-reading ONLY the diff, the plan, and the skills (no reliance on prior reasoning), and record the pass in the report.
    - **Outcome:** fix or explicitly justify each finding, re-run the tests, and include the review result in the report. Never report GREEN while a finding is unresolved.
- Report changes, exact Maven commands and results, and any remaining edge cases before considering the task complete.

## Mandatory Baby-Steps Execution (Thin Vertical Slices)
Implementation proceeds in thin vertical slices, never in one large batch:
1. **Slice size:** Each slice touches at most **4-6 production files** (tests and docs excluded). Split larger milestones into multiple slices.
2. **Living artifacts:** After each slice, update `api-tests.http` and `ARCHITECTURE.md` (see `architecture-map-sync/SKILL.md`) so they match the code.
3. **Verify GREEN:** Run `mvn.cmd test` and repeat until the whole suite is **GREEN**.
4. **STOP:** After a GREEN slice, **STOP** and report. Wait for manual inspection and explicit user approval before starting the next slice. Never chain slices without that approval.
