---
name: test-coverage-traceability
description: Enforces a JaCoCo coverage gate (>= 80% line, >= 75% branch on business logic packages) and requires a requirements-to-tests traceability matrix with measured coverage at the end of every slice.
---

# Test Coverage & Requirements Traceability

Apply this skill to every slice that adds or changes production code. It complements `plan-first-workflow/SKILL.md` (Red-before-Green TDD) by making coverage measurable and requirements auditable.

## 1. Minimum Coverage Threshold
1. **Scope (measured):** `com.platform.core.domain`, `com.platform.core.service`, `com.platform.core.api`, `com.platform.core.messaging`.
2. **Scope (excluded boilerplate):** `com.platform.core.config`, `com.platform.core.api.dto`, and every `*Application` class. Do not widen the exclusion list to hide untested logic.
3. **Thresholds (bundle level):**
   - Line coverage >= **80%**.
   - Branch coverage >= **75%**.
4. **Enforcement:** JaCoCo is configured in `core-service/pom.xml` (version in the root `pom.xml` property `jacoco.version`). During `mvn test` it:
   - attaches the agent (`prepare-agent`),
   - writes the report to `core-service/target/site/jacoco/index.html` and `jacoco.csv` (`report`, `test` phase),
   - fails the build when a limit is not met (`check`, `test` phase).
5. **Rules:**
   - Never lower a threshold, add an exclusion, or skip the `check` goal to make a build pass. Add the missing tests instead.
   - Coverage must come from tests that assert behavior; tests without assertions to inflate numbers are forbidden.
   - Keep the JaCoCo `includes` in sync when a new business package is introduced.

## 2. Requirements-to-Tests Traceability Matrix
At the end of every slice (after GREEN and the final regression audit, before asking for approval), output a concise Markdown table that maps EVERY item below to its concrete tests:
- each **functional requirement** of the slice,
- each **business invariant** (see `fintech-domain-rules/SKILL.md`),
- each **edge case** (validation failures, duplicates, replays, concurrency, boundary values, error mapping).

Required format:

| Type | ID | Requirement / Invariant / Edge Case | Test class#method(s) | Result |
|------|----|--------------------------------------|----------------------|--------|
| Requirement | R1 | ... | `FooServiceTest#shouldDoX` | PASS |
| Invariant | I1 | ... | `FooTest#rejectsNegativeAmount` | PASS |
| Edge case | E1 | ... | `FooControllerTest#returns409OnReplayWithDifferentHash` | PASS |

Followed by the measured coverage taken from the generated JaCoCo report (never estimated):

| Scope | Line % | Branch % | Threshold | Status |
|-------|--------|----------|-----------|--------|
| Business logic bundle | 91.2 | 82.0 | 80 / 75 | PASS |

Rules:
1. Every row must name at least one real, existing test method. A row with no test is shown as `UNCOVERED` and must be resolved (test added or requirement explicitly deferred with user approval) before the slice is considered done.
2. Read the percentages from `core-service/target/site/jacoco/jacoco.csv` or the HTML report after a real `mvn test` run in this session.
3. Report the per-package lowest-coverage class when the bundle is within 5 points of a threshold.
4. Keep the matrix concise: one row per requirement, invariant, or edge case; group several test methods in one cell when they prove the same row.
