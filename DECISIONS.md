# DECISIONS.md — Governance Record

> Formal decision log for the HamDars project. Each entry records what was decided, why, and by whom (the product owner). The format is deliberately lightweight so it stays current.

---

## DECISION-001 (BUG-001) — Weekly Planner Window Boundary

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** The weekly planner (`PlanService.generateWeekly()`) window is pinned to `[today .. today+6]`. Dates strictly before `today` are never planned, never deleted, and never replaced by the planner. `AutoPlanner.plan()` independently skips any date before `now.toLocalDate()` as defence in depth.

**Rationale:**
- The original bug (BUG-001, HIGH) caused the planner to build a `sat … sat+6` window that on non-Saturdays included already-past days. The delete range started at that past Saturday, destroying today's AUTO chunks, and the planner placed replacements on dates three days in the past.
- The fix clips the window at `today` in `generateWeekly()` and adds a universal past-date guard in `AutoPlanner.plan()`.
- Verified: JVM 634/634, device proof (Thu 2026-10-08 tap: 8→12 plan_chunks, all new rows ≥ today, yesterday's AUTO rows survived, exact revert over 15 digest tables).
- No UI changes; planner logic only.

**Commit:** `d19b073` — `fix(plan): BUG-001 — the weekly window never touches the past`

---

## DECISION-002 (Security Baseline) — WebRemote Posture

**Date:** 2026-10-13  
**Status:** PROVISIONAL (owner call pending)  
**Owner:** Product Owner

**Decision:** WebRemote (BUG-018) retains a **safe-by-default posture** pending explicit owner determination on hardening vs. acceptance. Current mitigations in place:
- Opt-in toggle (off by default)
- 192-bit bearer token + Keystore-backed passphrase
- Fail-closed tests (9 tests, genuinely covered)
- No CORS, custom `Authorization` header, `OPTIONS`→405

**Risks acknowledged (not yet resolved):**
- Wildcard bind (`ServerSocket(port)` — all LAN interfaces)
- No TLS (cleartext bearer token, passphrase, full DB on `GET /api/backup`)
- No `Host` header validation (DNS-rebinding exposure)
- Destructive deletes with no service validation, no soft delete, no undo (BUG-014)
- Unbounded `newCachedThreadPool()`, no per-source rate limiting

**Owner call required:** Accept current risk posture as opt-in LAN tool, or harden (bind specific interface, TLS, per-source throttling, service-layer deletes with validation/undo).

**Commit:** tracked in `docs/01-audit/BUG_TRIAGE.md` (BUG-018) and `RISK_REGISTER.md` (RISK-008)

---

## DECISION-003 (Governance Baseline) — Formal Adoption of DECISIONS.md and FEEDBACK_LOG.md

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** The repository formally adopts `DECISIONS.md` and `FEEDBACK_LOG.md` at the repo root as the canonical governance log per `AI_HANDOFF.md` §10 and §20. All future architectural, security, product, and process decisions must be recorded here. The `AI_HANDOFF.md` §20 handoff protocol is updated to reference these files.

**Rationale:**
- Prior Phase 1 close-out identified missing governance artifacts (AI_HANDOFF.md §20).
- The repo's quality argument rests on "every claim can be re-run from a fresh clone"; governance records must be equally reproducible and reviewable.
- These logs are commit-tracked, reviewable in PRs, and survive machine switches.

**Commit:** this entry.