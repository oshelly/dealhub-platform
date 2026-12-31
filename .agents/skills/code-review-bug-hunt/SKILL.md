---
name: code-review-bug-hunt
description: Prioritized, read-only bug and clean-code audit checklist for existing code (correctness, precision, concurrency, naming, error handling, persistence) with severity-ranked output, plus an opt-in Pegging debugging method for complex bugs.
---

# Code Review Bug Hunt

Use this skill to audit existing code for bugs and clean-code problems, and (only with explicit approval) to diagnose complex bugs with temporary debug pegs.

## Part 1: Prioritized Audit Checklist (Read-Only)
The audit NEVER edits files. Read the code under review AND its nearby tests first; never guess. Any fix is proposed and goes through the normal Plan-Only workflow (`plan-first-workflow/SKILL.md`).

Work through the categories in priority order:

1. **Correctness & Edge Cases:** null handling, off-by-one errors, empty/boundary inputs, broken or unreachable state transitions, unclosed resources.
2. **Conversions & Precision:** `double`/`float` in monetary, tax, or proration math (use `BigDecimal`), missing `RoundingMode`, implicit narrowing or truncating casts, UTC/timezone drift (`LocalDateTime` vs `Instant`/`OffsetDateTime`). See `fintech-domain-rules/SKILL.md`.
3. **Concurrency & Multi-Tenancy:** check-then-act race conditions, missing `@Version` or `FOR UPDATE` on contended rows, missing `tenant_id` isolation filters, network I/O inside `@Transactional`. See `fintech-domain-rules/SKILL.md` and `database-flyway-design/SKILL.md`. Tenant and locking checks apply only where those constructs exist in the codebase; their absence on shared mutable state is itself a finding.
4. **Clean Code & Naming:** names that lie about side effects or units, methods longer than 30 lines, magic numbers/strings, boolean flag parameters, dead code. Default severity is `LOW` unless the issue hides a bug.
5. **Error Handling & Logging:** swallowed exceptions, silent `catch` blocks without error context, catching generic `Exception`/`Throwable`, stack traces or SQL leaked to clients, missing `LogContext` (`TID`/`SID`), PII or secrets in logs. See `exception-hierarchy/SKILL.md`, `informative-api-errors/SKILL.md`, and `observability-mdc/SKILL.md`.
6. **Persistence & Performance:** N+1 queries inside loops, unbounded `findAll()`, missing indexes on `WHERE`/`JOIN` columns.

### Severity
- `CRITICAL`: money loss or corruption, data corruption, cross-tenant data leak, security exposure.
- `HIGH`: race or precision bug on a reachable path.
- `MEDIUM`: latent bug, reliability or performance risk.
- `LOW`: naming, style, dead code.

### Required Output
Report ONLY verified findings, ranked `CRITICAL` to `LOW`. Each finding states:
- **Location:** `file:line`.
- **Failure scenario:** concrete input/state leading to the wrong result, including the root cause.
- **Minimal fix:** the smallest change that resolves it.

If nothing is found, state that explicitly. Do not speculate or pad the report.

## Part 2: Pegging Debugging Method (Opt-In, Complex Bugs Only)
Pegging is NEVER used by default. Use it only for complex bugs (concurrency, async flows, multi-step state machines) where static inspection is insufficient.

### Trigger & Approval Gate
1. Recommend Pegging in the plan and list the exact peg locations (`file:line` and purpose).
2. Wait for the explicit user phrase `Approved — plant pegs` before adding any probe.
3. That phrase also authorizes ONE targeted reproduction run (a single test or request, never the full suite). Infrastructure such as `docker compose up` still requires the user to start it.
4. Temporary non-behavioral pegs are exempt from Red-before-Green. Any actual fix still follows the full Plan-First and TDD workflow.

### Plant
- Record the list of files touched, because the repository may have no commits to diff against.
- Insert numbered temporary pegs at entry, decision, and exit boundaries: `log.debug("[PEG-1] ...")`.
- Log entity IDs, state, and lock versions only. No PII or secrets. Follow `verbose-dev-observability/SKILL.md`: parameterized messages, `TID`/`SID` from the MDC.

### Diagnose
- Reproduce the issue once and trace the `[PEG-*]` lines by `TID`.
- Output a structured comparison: **Actual Peg Flow vs. Expected Flow**, **Root Cause `file:line`**, and **Permanent Monitoring Anchor** (the single place worth a permanent log).
- Write the diagnosis in chat during `[MODE: TIMEBOX-40M]`. Write `BUG_DIAGNOSIS_<ID>.md` only outside that mode or on explicit request.

### Prune & Verify
- Remove ALL temporary `[PEG-*]` probes from every recorded file.
- Verify with `grep -rn "\[PEG-" .` over the whole repository: zero matches required.
- Keep at most ONE clean permanent log at the appropriate level (`INFO`, `WARN`, or `DEBUG`) for production monitoring, and re-check it against `verbose-dev-observability/SKILL.md`.

## Part 3: Baby-Steps Bug-Fix Iteration
Applies whenever a bug found by Part 1 (or Part 2) is fixed, with or without `[MODE: TIMEBOX-40M]`. A fix starts only after the user approves a plan for it.

### One Bug Per Iteration
- Fix exactly ONE bug per iteration, highest severity first. Never batch several bugs into one change.
- After the fix, STOP for manual diff review and explicit user approval before starting the next bug.

### Targeted Tests (Regression + Red-before-Green)
Every bug fix MUST follow these steps, even inside `[MODE: TIMEBOX-40M]`. Run only targeted test classes, never the full suite (`-Dtest=...`):
1. **Capture "Before":** Record the broken lines from the working copy before editing (the repository may have no commits to diff against).
2. **Regression baseline:** Run ONLY the existing unit tests covering the affected class/area: `mvn.cmd -pl core-service test -Dtest=<AffectedTests>`. If no existing test covers the area, state that explicitly.
3. **RED:** Write ONE fast, targeted unit test that reproduces the exact bug and confirm it fails for the expected reason.
4. **GREEN:** Apply the minimal fix, then re-run ONLY the reproducing test plus the affected unit tests, and confirm they pass.

### Change-List
End every single-bug iteration with a concise Change-List:

`File:Line | Before (Broken) | After (Fixed)`

### Atomic Per-Bug Git Commit (Explicit Exception to the General No-Commit Rule)
Only after the user explicitly approves THIS bug's fix:
- Stage ONLY the files modified for this bug, including its reproducing test: `git add <specific-files>`. Never use `git add .` or `git add -A`.
- Confirm that no temporary `[PEG-` probes remain (`grep -rn "\[PEG-" .` returns zero matches) before staging.
- Create one dedicated atomic `git commit`. The message body MUST contain:
    - (a) **Root Cause:** what failed and why.
    - (b) **Fix:** the exact behavioral/code change.
    - (c) **Verification:** which reproducing and regression tests passed.
    - (d) **Spec / Rule Reference:** the relevant `SPEC.md` section or `SKILL.md` rule when the bug is grounded in a documented requirement or invariant, or `N/A` if the fix is purely defensive.
- Never push, never `--amend`, never `--no-verify`. If a hook fails, fix the cause and create a new commit.
- Branch creation, pushing, and pull requests still require explicit user approval.
