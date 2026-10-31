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

## DECISION-004 (PD-001) — Unified Task Entity with Typed Foreign Keys

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Single `tasks` table with `domain` enum (STUDY/WORK/PERSONAL) NOT NULL + nullable `courseId` (FK→courses), `projectId` (FK→work_projects), `milestoneId` (FK→milestones), all `ON DELETE SET NULL`; `domain` indexed. One planning algorithm, cross-domain queries enabled.

**Rationale:**
- Reuses existing Task entity; avoids schema duplication
- **Preserves SQLite referential integrity**; eliminates orphan records on course/project deletion
- Enables indexed cross-domain daily queries
- `courseId` links to courses (Study), `projectId` to work_projects (Work), `milestoneId` to milestones (Personal/Work)

**Trade-offs:**
- All domains share all columns (some nullable per domain)
- Requires nullable FKs per domain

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

## DECISION-009 (PD-006) — Repository Layer: Architecture Spec (Phase 5), Implementation (Phase 6)

**Date:** 2026-10-13  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** The architectural requirement for a complete Repository layer across all 20 entities is an **architecture specification deliverable for Phase 5** and an **implementation deliverable for Phase 6**. No repository or feature implementation code will be written before Phase 6. Phases 3 (UX/IA), 4 (Visual/tldraw), and 5 (Tech Architecture) remain strictly design, contract, and architecture gates.

**Rationale:**
- DEBT-ARCH-1: 5 tables have no service (courses, sessions, fixed_blocks, habits, habit_checks)
- BUG-014: WebRemote writes DAOs directly (9 sites)
- Validation must live in Services, not ViewModels or WebRemote
- Architecture specification deliverable for Phase 5, implementation for Phase 6

**Trade-offs:**
- Significant refactoring effort scheduled for Phase 6
- Phases 3 (UX/IA), 4 (Visual/tldraw), and 5 (Tech Architecture) remain strictly design, contract, and architecture gates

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

## DECISION-012 (PD-010) — Encrypted Notes with FTS-Aware Design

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

## DECISION-013 (UXD-001) — Global Navigation Model

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** 4-item Bottom Navigation Bar (Today, Tasks, Calendar, More) + Domain Switcher in Today Hub header (dropdown: All/Study/Work/Personal). Today Hub is primary landing screen; domain switcher filters Tasks & Calendar tabs.

**Rationale:**
- Accommodates 3 domains + shared Today Hub without clutter
- Today Hub is highest-frequency screen (per personas)
- Domain switcher in header keeps bottom nav stable
- Avoids BUG-003/004 by separating navigation from domain filtering

**Trade-offs:**
- Domain switching requires extra tap vs. 5 explicit tabs
- Domain switcher less discoverable than tab

**Traceability:**
- INFORMATION_ARCHITECTURE.md: §1, §5
- USER_FLOWS.md: Flow 1,5
- UX_CONTRACT.md: §3.1
- PRODUCT_DECISIONS.md: PD-001, PD-006
- BUG_TRIAGE.md: BUG-003, BUG-004

---

## DECISION-014 (UXD-002) — Modal/Sheet Consolidation: Single HamSheet Component

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Single `HamSheet` component replaces FormKit.FormSheet, HamSheet (old), ModalBottomSheet, AlertDialog (simple). Full-screen Dialog for immersive tasks (Task Form, Meeting Note, Note Form, Course Form).

**Rationale:**
- Solves BUG-011: 4 fragmented sheet/dialog mechanisms (FormKit.FormSheet, HamSheet, ModalBottomSheet, ~12 AlertDialogs)
- Single canonical pattern reduces cognitive load & maintenance
- Consistent chrome, padding, dismissal behavior

**Trade-offs:**
- Less flexibility than specialized components
- Migration effort for existing screens

**Traceability:**
- USER_FLOWS.md: Flow 2,3,5
- UX_CONTRACT.md: §3
- BUG_TRIAGE.md: BUG-011
- TECH_DEBT.md: DEBT-UI-3

---

## DECISION-015 (UXD-003) — Backstack Contract & Bug Fixes

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Navigation backstack contract with explicit bug fixes:

**Core Rules:**
- Hub ↔ Hub: `popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true` — preserves scroll/state
- Hub → Child: `navigate(route)` — child pushed; back restores parent
- Child → Detail: `navigate(route)` — detail pushed; back restores parent
- Deep Link: `popUpTo(startDestination) { inclusive = true }` — clears backstack
- Tab Re-select: `popBackStack(route, inclusive = true); navigate(route)` — clears children, scrolls top, refreshes
- Tab Switch: `popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true` — preserves both tabs

**Bug-003 Fix (More Tab Stranded):**
```kotlin
when (tab.route) {
    "more" -> navigate("more") {
        popUpTo("more") { inclusive = true }  // Force pop to hub, discard children
        launchSingleTop = true
        restoreState = false  // Don't restore child state
    }
    else -> standardTabSwitch(tab.route)
}
```

**Bug-004 Fix (Tab Selection on Child Routes):**
```kotlin
val selected = currentRoute.startsWith(tab.route)  // Prefix match, not exact
```

**Rationale:**
- BUG-003: More tab stranded on last child due to `restoreState=true` restoring popped subtree
- BUG-004: Exact route match fails on child routes; prefix match restores tab highlighting

**Traceability:**
- INFORMATION_ARCHITECTURE.md: §3.3, §3.4
- USER_FLOWS.md: All flows
- UX_CONTRACT.md: §1
- BUG_TRIAGE.md: BUG-003, BUG-004

---

## DECISION-016 (UXD-004) — Accessibility Standard

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:**
- Minimum 48×48dp touch targets for all interactive elements (`Modifier.minimumInteractiveComponentSize()`)
- Mandatory `contentDescription` for all interactive elements; `null` for decorative
- `LiveRegion` for async results (planner toast, backup result, AI advisor) — `Polite` for success, `Assertive` for errors
- TalkBack traversal order = visual order (RTL: right→left, top→bottom)
- Consolidated `Modifier.semantics` strategy for clickable rows

**Rationale:**
- DEBT-UI-7: Accessibility is convention, not enforcement — no tests, no scanner, no semantics strategy
- TalkBack walk required for Phase 3 gate
- 48dp minimum per Material 3 / WCAG 2.1 AA

**Trade-offs:**
- Slightly larger UI elements
- Extra development effort for semantics

**Traceability:**
- INFORMATION_ARCHITECTURE.md: §6
- UX_CONTRACT.md: §5
- TECH_DEBT.md: DEBT-UI-7
- PRODUCT_DECISIONS.md: PD-004, PD-010

---

## DECISION-017 (UXD-005) — State Feedback Contract

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Standardized state feedback across all 24 destinations:

| State | Component | Rules |
|-------|-----------|-------|
| **Empty** | `HamEmptyState` | Icon + Message + CTA (where applicable) |
| **Loading** | `HamSkeleton` | Shape-matched shimmer; exact content shape match |
| **Error** | `HamErrorBanner` | Message + Retry action + Dismiss |
| **Success** | Toast + Haptic | Green toast + light haptic; 2s auto-dismiss |

**Priority Order:** Empty > Loading > Error > Content

**Rationale:**
- BUG-008: Vocab deck loading flag never read — no skeleton shown
- DEBT-UI-4: 12/24 destinations have empty state, 5 have loading, 4 have none
- Standardized skeletons eliminate flash-of-empty-content

**Trade-offs:**
- More design/dev effort per screen
- Skeleton maintenance overhead

**Traceability:**
- USER_FLOWS.md: All flows
- UX_CONTRACT.md: §2
- BUG_TRIAGE.md: BUG-008
- TECH_DEBT.md: DEBT-UI-4

---

## DECISION-018 (UXD-006) — Sheet Contract: Single HamSheet

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Single `HamSheet` component replaces FormKit.FormSheet, HamSheet (old), ModalBottomSheet, AlertDialog (simple). Full-screen Dialog for immersive tasks (Task Form, Meeting Note, Note Form, Course Form).

**HamSheet Spec:**
- Peek: 50% screen height (min 400dp)
- Expanded: 90% screen height (max 720dp)
- Drag handle: 40×4dp centered
- Backdrop: 50% alpha, dismiss on tap
- Dismiss: Swipe down, backdrop tap, back button
- Corners: 24dp top
- Animation: Spring (stiffness=300, damping=30)
- Padding: 24dp horizontal, 16dp vertical

**Migration Map (Bug-011 Fix):**
| Legacy | Migrated To |
|--------|-------------|
| FormKit.FormSheet | HamSheet |
| HamSheet (old) | HamSheet (new) |
| ModalBottomSheet | HamSheet |
| AlertDialog (simple) | HamConfirmationDialog |
| AlertDialog (complex) | FullScreenDialog |

**Rationale:**
- BUG-011: 4 fragmented mechanisms (FormKit.FormSheet, HamSheet, ModalBottomSheet, ~12 AlertDialogs)
- DEBT-UI-3: Migration acknowledged incomplete; new screens have no rule

**Traceability:**
- USER_FLOWS.md: Flow 2,3,5
- UX_CONTRACT.md: §3
- BUG_TRIAGE.md: BUG-011
- TECH_DEBT.md: DEBT-UI-3

---

## DECISION-019 (UXD-007) — RTL Contract

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:**
- Forced RTL: `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)`
- Font: `Vazirmatn` (variable font, weights 300-700)
- Persian digits: `toPersianDigits()` for display, `toLatinDigits()` for parse
- Icons: `autoMirrored = true` for directional icons
- Layout: `start`/`end` padding/margin (not left/right); `Alignment.Start` = RTL right
- Shaping: HarfBuzz via `AndroidFont` — automatic for Persian/Arabic

**Rationale:**
- PD-004: Planner button label «چیدن برنامه هفته»
- PD-010: Private notes FTS-aware (Persian digits in FTS)
- audit_strings.py compliance (0 Arabic letter/non-ZWNJ spellings)

**Trade-offs:**
- Extra conversion logic for digits
- Layout direction overrides

**Traceability:**
- INFORMATION_ARCHITECTURE.md: §6
- UX_CONTRACT.md: §6
- PRODUCT_DECISIONS.md: PD-004, PD-010

---

## DECISION-020 (UXD-008) — Single Motion Token System

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Single `HamMotion` system (deprecate `core/format/Motion`). Tokens: Standard 180ms, Emphasized 300ms, Spring 0.78/520. Migrate 35 raw `tween`/`spring` literals.

**Rationale:**
- DEBT-UI-1 / BUG-010: Two token systems (HamMotion 180/300ms vs Motion 240/320ms) + 35 raw literals
- Single source of truth for motion; auditability; design system integrity

**Trade-offs:**
- Migration effort for 35 raw literals
- Slight timing changes may affect feel

**Traceability:**
- UX_CONTRACT.md: —
- TECH_DEBT.md: DEBT-UI-1
- BUG_TRIAGE.md: BUG-010

---

## DECISION-021 (UXD-009) — Loading Skeletons for All Async Surfaces

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** `HamSkeleton` matching content shape for ALL async surfaces:
- Today Hub: Habit Rings (circular), Task List (card rows), Calendar (grid)
- Tasks List: Card rows (title, meta, badge)
- Course Detail: Header, Tabs, List items
- Vocab Deck: Card grid (5×4)
- Meeting Notes: Card rows

**Rationale:**
- BUG-008: Vocab deck loading flag never read — no skeleton shown
- DEBT-UI-4: 12/24 destinations have empty, 5 loading, 4 have none
- Shape-matched shimmer eliminates flash-of-empty-content

**Traceability:**
- USER_FLOWS.md: All flows
- UX_CONTRACT.md: §2.1
- BUG_TRIAGE.md: BUG-008
- TECH_DEBT.md: DEBT-UI-4

---

## DECISION-022 (UXD-010) — Touch Target Minimum 48×48dp

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:** Minimum 48×48dp touch targets for all interactive elements via `Modifier.minimumInteractiveComponentSize()`. TalkBack traversal order = visual order (RTL).

**Rationale:**
- DEBT-UI-7: Accessibility convention, not enforcement
- Material 3 / WCAG 2.1 AA baseline
- TalkBack walk required for Phase 3 gate

**Traceability:**
- INFORMATION_ARCHITECTURE.md: §6
- UX_CONTRACT.md: §5
- TECH_DEBT.md: DEBT-UI-7

---

## DECISION-023 (UXD-011) — Form Input Contract

**Date:** 2026-10-14  
**Status:** ACCEPTED  
**Owner:** Product Owner

**Decision:**
- Inline validation on blur + submit; error text below field in red
- Auto-focus first field on dialog/sheet open
- IME Action: `next` → focus next field; `done` → submit
- Persian digits: `toLatinDigits()` before parse; `toPersianDigits()` for display
- Jalali date picker (custom); 24h time picker

**Rationale:**
- Consistent input behavior across all forms
- Persian-first input handling (PD-004)
- Prevents silent parse failures

**Traceability:**
- USER_FLOWS.md: Flow 2
- UX_CONTRACT.md: §4
- PRODUCT_DECISIONS.md: PD-004

---
## DECISION-024 (Phase 6 / Slice 4) — One Migration for the Deferred v7 Plan

**Date:** 2026-10-31

**Decision:** All schema pieces that `DATA_MODEL.md` planned for v7 but
Slice 3 did not ship (work-project lifecycle columns,
`meeting_notes.actionItemsJson`, the `notes` table, `ai_local_model.fileExists`,
`settings.webremoteTokenHash`) land together in a single **MIGRATION_7_8**.

**Rationale:** They were one plan; splitting them across three schema
versions would churn the exported schema files and the connected migration
tests for no benefit. v7 is treated as shipped and immutable (it already ran
on the owner's device).

**Consequences:** Schema v8 + exported `8.json`; backup format v7 (work
tables + notes; v1–v6 backups still import with empty work sections).

---

## DECISION-025 (Phase 6 / Slice 4) — WorkRepository, Concrete-Class Pattern

**Date:** 2026-10-31

**Decision:** `WorkRepository` follows the shipped `TaskRepository` shape
(concrete `@Singleton` class wrapping services), not the interface+impl
split `DOMAIN_MODEL.md` sketches.

**Rationale:** One pattern per codebase; Slice 3 already established the
concrete shape and it has served the app through 680+ tests. Introducing a
second repository style for one domain would be churn, not architecture.

---

## DECISION-026 (Phase 6 / Slice 6) — Startup Contract: Read-Only Except Self-Heal

**Date:** 2026-10-31

**Decision:** Cold start writes nothing (BUG-005) with exactly one exception:
`AiSettingsRepository.verifyLocalModel()` may correct a drifted model row
(READY-but-file-gone → MISSING, or a stale `fileExists` flag). A healthy
model writes nothing.

**Rationale:** DOMAIN_MODEL §2 (read-only launch) and §3 (startup model
verification) pull in opposite directions; the self-heal reconciliation
keeps both true in the steady state while never leaving a bogus READY on
disk. Chelleh evaluation persists only on check-in / grace backfill / detail
open / the evening nudge alarm.

---

## DECISION-027 (Phase 6 / Slice 6) — WebRemote: Loopback + reserved Token-Hash Column

**Date:** 2026-10-31

**Decision:** The WebRemote server binds `127.0.0.1` only (BUG-018); the PC
workflow is `adb reverse tcp:51216 tcp:51216`. The Bearer session gate, the
passphrase store (`hamdars_webremote` EncryptedSharedPreferences) and the
fail-closed behaviour are the already-shipped Part-B design and are kept.
`settings.webremoteTokenHash` remains a **reserved NULL column**: the
passphrase hash stays in the ESPrefs-backed store, which never enters
backups — strictly safer than the exported settings table.

**Rationale:** The LAN was the attack surface, not the token format; the
shipped auth chain was already device-verified (P0). Same reserved-column
pattern as `AiRemoteConfig.retryMax`.

---
