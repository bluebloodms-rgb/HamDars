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

---

## DECISION-004 (PD-001) — Unified Task Entity with Domain Context

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Single `tasks` table with `domain` enum (STUDY/WORK/PERSONAL) NOT NULL + nullable `contextId` (FK to course/project/milestone) + nullable `milestoneId`. One planning algorithm, cross-domain queries enabled.

**Rationale:**
- Reuses existing Task entity; avoids schema duplication
- Single AutoPlanner algorithm works across all domains
- Cross-domain queries trivial (filter by `domain`)
- `contextId` links to course (Study), project (Work), milestone (Personal/Work)

**Trade-offs:**
- All domains share all columns (some nullable per domain)
- Less type safety per domain vs. separate tables

**Traceability:**
- FEATURE_MAP.md: Tasks shared system, W-002, P-001, P-002
- PERSONAS.md: All 3 personas
- PRODUCT_DECISIONS.md: PD-001, PD-009

---

## DECISION-005 (PD-002) — Chelleh Engine as Generic Goal Framework

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Split goal tracking: (1) Daily habits/routines → Chelleh engine (40-day challenges, grace backfill, rollover evaluation); (2) Milestone goals → Personal Projects with tasks.

**Rationale:**
- Chelleh engine verified for 40-day habit streaks (17 tests)
- Forcing all goals into 40-day container is artificial
- Milestone goals (e.g., "Read 12 books") better modeled as Project + Tasks
- Reuses proven engine; avoids duplicate habit logic

**Trade-offs:**
- Two goal models coexist (streaks vs. milestones)
- Requires clear UI distinction

**Traceability:**
- FEATURE_MAP.md: F-008, P-002, P-003
- PERSONAS.md: All 3 personas
- PRODUCT_DECISIONS.md: PD-002
- BUG_TRIAGE.md: BUG-005

---

## DECISION-006 (PD-003) — AI Role = Assistive Organizer Only

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** AI capabilities limited to: (1) Local rule-based NL parsing (offline), (2) Daily digest briefing, (3) Confirm-gated task creation via agent. No proactive scheduling, no burnout prediction, no autonomous re-planning.

**Rationale:**
- Current implementation well-tested (247 tests across 20 files)
- Offline-first mandate: no cloud inference dependency
- Confirm-gated agent already implemented (two-phase confirm)
- No autonomous actions without explicit user confirmation

**Trade-offs:**
- No proactive scheduling / burnout prediction
- No cross-domain intelligence without explicit query

**Traceability:**
- FEATURE_MAP.md: F-014, F-015, AI Assistant shared system
- PERSONAS.md: All 3 personas (AI briefing + NL parse)
- AI_HANDOFF.md: AI scope

---

## DECISION-007 (PD-004) — Planner Button Label «چیدن برنامه هفته»

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Weekly planner button labeled «چیدن برنامه هفته» (distinct from timetable tab «برنامه هفتگی»).

**Rationale:**
- BUG-002: Two distinct actions shared identical label «برنامه هفتگی»
- Write-action (run planner) vs. Read-action (navigate to timetable) now distinguished
- Verified on device: reduces accidental planner triggers

**Traceability:**
- FEATURE_MAP.md: F-005
- PERSONAS.md: Persona 1, 3
- BUG_TRIAGE.md: BUG-002
- PRODUCT_DECISIONS.md: PD-004

---

## DECISION-008 (PD-005) — WebRemote Safe-by-Default Posture

**Date:** 2026-10-13  
**Status:** PROVISIONAL (owner call required)  
**Owner:** Product Owner

**Decision:** WebRemote restricted to localhost-only bind; TLS required for LAN access; Host header validation; per-source rate limiting; service-layer deletes with validation.

**Rationale:**
- BUG-018 HIGH: Wildcard bind, no TLS, no Host validation, destructive deletes
- Opt-in toggle + bearer token insufficient for cleartext LAN exposure
- Safe-by-default: localhost-only by default; LAN requires explicit TLS cert

**Risks Acknowledged:**
- LAN access requires TLS cert provisioning
- Owner must explicitly enable LAN mode

**Traceability:**
- FEATURE_MAP.md: F-018, WebRemote
- BUG_TRIAGE.md: BUG-018
- TECH_DEBT.md: DEBT-NET-1
- DECISIONS.md: DECISION-002
- PRODUCT_DECISIONS.md: PD-005

---

## DECISION-009 (PD-006) — Repository Layer for All Entities

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** All 20 tables get a Repository before Phase 3. No direct DAO writes from UI, AI, or WebRemote. All writes go through Services/Repositories.

**Rationale:**
- DEBT-ARCH-1: 5 tables have no service (courses, sessions, fixed_blocks, habits, habit_checks)
- BUG-014: WebRemote writes DAOs directly (9 sites)
- Validation must live in Services, not ViewModels or WebRemote

**Trade-offs:**
- Significant refactoring effort before Phase 3
- New Services needed: CourseService, SessionService, HabitService, FixedBlockService

**Traceability:**
- FEATURE_MAP.md: All (architectural)
- BUG_TRIAGE.md: BUG-014
- TECH_DEBT.md: DEBT-ARCH-1
- DECISIONS.md: DECISION-002
- PRODUCT_DECISIONS.md: PD-006

---

## DECISION-010 (PD-007) — Idempotent Launch (No Silent Mutations)

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** `chellehService.evaluateAll()` requires explicit user trigger or scheduled with notification. No silent data mutations on cold start.

**Rationale:**
- BUG-005: Cold start silently mutates growth-habit data (chellehs 6→8→10 observed)
- FEEDBACK-001 #3: Silent mutations break debugging trust
- `evaluateAll()` moved to explicit user action or scheduled with notification

**Trade-offs:**
- Users must manually trigger rollover or enable scheduled with notification
- Slight UX friction for automatic rollover

**Traceability:**
- FEATURE_MAP.md: F-008, P-003
- PERSONAS.md: All 3 personas (trust)
- BUG_TRIAGE.md: BUG-005
- FEEDBACK_LOG.md: FEEDBACK-001 #3
- TECH_DEBT.md: DEBT-DATA-1
- PRODUCT_DECISIONS.md: PD-007

---

## DECISION-011 (PD-008) — Repository Pattern for WebRemote

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** WebRemote writes through Services/Repositories, never DAOs directly. All 9 direct DAO write sites refactored.

**Rationale:**
- BUG-014: AGENTS.md DAO invariant false for WebRemote (9 direct DAO writes)
- DECISION-002: WebRemote safe-by-default requires service-layer validation
- Validation, undo, soft-delete must live in Services

**Traceability:**
- FEATURE_MAP.md: F-018, WebRemote
- BUG_TRIAGE.md: BUG-014
- TECH_DEBT.md: DEBT-ARCH-1
- DECISIONS.md: DECISION-002
- PRODUCT_DECISIONS.md: PD-008

---

## DECISION-012 (PD-009) — Task Entity Domain Detail

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Single `tasks` table with `domain` enum (STUDY/WORK/PERSONAL) NOT NULL + nullable `contextId` (FK to course/project/milestone) + nullable `milestoneId`.

**Rationale:**
- PD-001 detail; enables domain-filtered queries, cross-domain planning, context linking
- `contextId`: FK to course (Study), project (Work), milestone (Personal/Work)
- `milestoneId`: Optional link to Milestone entity

**Traceability:**
- FEATURE_MAP.md: Tasks shared system, W-002, P-001, P-002
- PERSONAS.md: All 3 personas
- PRODUCT_DECISIONS.md: PD-001, PD-009

---

## DECISION-013 (PD-010) — Encrypted Notes with FTS-Aware Design

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Private Notes encrypted via AES-256-GCM (Keystore), biometric gate (BiometricPrompt). Titles/dates in FTS; encrypted bodies excluded from FTS. AES-256-GCM key generated via Keystore.

**Rationale:**
- Threat model: Casual physical snooping (unlocked phone handed to colleague)
- SQLite in `data/data/com.hamdars/` already sandboxed on non-rooted devices
- Keystore AES-256-GCM + BiometricPrompt follows existing pattern (AI API keys)
- FTS Trade-off: Encrypted bodies excluded from global FTS; titles/dates remain searchable

**Trade-offs:**
- Private note bodies not searchable via global FTS
- Titles/dates remain in FTS for discovery

**Traceability:**
- FEATURE_MAP.md: P-001, Notes shared system
- PERSONAS.md: All 3 personas
- PRODUCT_DECISIONS.md: PD-010

---