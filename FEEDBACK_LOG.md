# FEEDBACK_LOG.md — Phase Exit Reviews & Stakeholder Feedback

> Structured log of phase exit reviews, stakeholder feedback, and action items. Each entry is a formal finding from a phase review, not an ad-hoc comment.

---

## FEEDBACK-001 — Phase 1 Exit Review

**Date:** 2026-10-13  
**Phase:** 1 — Deep Audit  
**Status:** IN_PROGRESS  
**Reviewer:** AI session (acting as phase gatekeeper)

### Findings

| # | Area | Finding | Severity | Evidence |
|---|------|---------|----------|----------|
| 1 | Governance | Missing governance logs (`DECISIONS.md`, `FEEDBACK_LOG.md`) at repo root. Required by `AI_HANDOFF.md` §10/§20. | HIGH | `ls` at repo root; `AI_HANDOFF.md` §20 protocol references these files |
| 2 | Test Safety | `filesDir` not covered by `tooling/pretest_backup.sh`. Two `connectedAndroidTest` runs uninstalled the app and wiped the owner's 1.6 GB on-device model (`files/models/qwen15b.task`). Backup script only protects `databases/`. | HIGH | BUG-024 (filed in `BUG_TRIAGE.md`); two instrumented runs both lost the model; re-seeded via documented HF recipe |
| 3 | Data Mutation | BUG-005: cold start silently mutates growth-habit data (`chellehs`/`growth_habits`). `HamdarsApp.onCreate` runs `chellehService.evaluateAll()` on every cold start; `MainActivity.onCreate` runs `scheduleAll()`. Measured: chellehs 6→8→10 across relaunches with zero user action. | MEDIUM | `docs/00-baseline/OBSERVED_BUGS.md` BUG-005; re-observed in Phase 1 (8→10 on 2026-10-13 relaunches) |
| 4 | Test Coverage | Zero Compose UI tests, zero screenshot tests, zero Robolectric. 15 instrumented tests (5 migrations, 3 perf, 7 others) run outside the gate. `DEBT-TEST-1`, `DEBT-TEST-2`. | MEDIUM | `DEBT-TEST-1`, `DEBT-TEST-2` in `TECH_DEBT.md`; `verify.sh` only runs unit tests |
| 5 | Build Reproducibility | Fresh clone cannot build — bundled JDK 17 is git-ignored; manual `JAVA_HOME` export required. No toolchain declaration. `DEBT-BUILD-1`. | HIGH | `DEBT-BUILD-1` in `TECH_DEBT.md`; AGENTS.md banner warns about this |
| 6 | WebRemote Security | BUG-018 (HIGH) remains open: wildcard bind, no TLS, no Host validation, destructive deletes, no per-source throttling. Current posture is "opt-in + bearer token" — owner call pending. | HIGH | BUG-018 in `BUG_TRIAGE.md`; `DEBT-NET-1` in `TECH_DEBT.md` |
| 7 | Lint | Android Lint runs only online (artifact not cached offline). One intentional error (BOM constant `VocabCsv.kt:23`) + 28 warnings. | LOW | `lintDebug` online: 1 error (intentional BOM) + 28 warnings catalogued |
| 8 | Accessibility | TalkBack walk blocked — Samsung TalkBack refuses `settings put` enablement via ADB; needs Settings-UI consent. Static sweep done: 17 contentDescriptions, 12 null (decorative ok), 31 bare `.clickable` without role/label. | LOW | Phase 1 unknowns sweep; static sweep done; TalkBack walk requires manual device interaction |

### Blockers for Phase 2 Start

- [ ] Governance logs initialized (`DECISIONS.md`, `FEEDBACK_LOG.md`) — **this entry resolves #1**
- [ ] Owner decisions on BUG-002 (wording), BUG-014/017/018 (WebRemote posture), jev-1.13 funding
- [ ] `filesDir` protection in `pretest_backup.sh` or documented waiver
- [ ] Decision on BUG-005 habit mutation: user-visible notice? failure-day attribution?

### Status

**IN_PROGRESS** — Governance logs being initialized in this session (`DECISIONS.md`, `FEEDBACK_LOG.md`). Remaining items require owner decisions or Phase 2 scope.

---

## FEEDBACK-002 — Phase 2 Product Definition Review

**Date:** 2026-10-13  
**Phase:** 2 — Product Definition  
**Status:** IN_PROGRESS  
**Reviewer:** AI session (acting as phase gatekeeper)

### Findings

| # | Area | Finding | Severity | Evidence |
|---|------|---------|----------|----------|
| 1 | Product Vision | Core vision, 3 domains, 7 shared systems defined. Architectural pillars from tech debt mitigations documented. | HIGH | `docs/02-product/PRODUCT_VISION.md` |
| 2 | Personas | 3 concrete personas (Working Student, Researcher/Intern, Transitioning Grad) with day-in-life workflows across 7 shared systems. | HIGH | `docs/02-product/PERSONAS.md` |
| 3 | Feature Map | 26 existing features mapped to domains/shared systems; 6 new Work capabilities; 3 justified Personal features; 7 horizontal systems defined. Phase 6 MVP aggressively pruned. | HIGH | `docs/02-product/FEATURE_MAP.md` |
| 3 | Product Decisions | 10 binding decisions (PD-001..PD-010) recorded with traceability matrix. Owner calls on 5 items resolved. | HIGH | `docs/02-product/PRODUCT_DECISIONS.md`; `DECISIONS.md` (DECISION-004..013) |
| 4 | Governance | `DECISIONS.md` extended with 10 new entries (DECISION-004..013). `FEEDBACK_LOG.md` updated with this entry. | MEDIUM | `DECISIONS.md`, `FEEDBACK_LOG.md` |
| 5 | Open Owner Questions | 0 remaining — all 5 Phase 2 questions resolved by owner. | LOW | Resolved in Phase 2 input |

### Resolved Owner Questions (Phase 2 Input)

| # | Question | Resolution |
|---|----------|------------|
| 1 | Meeting Notes: Multi-user? | **Single-user only** — offline-first mandate prohibits sync infrastructure |
| 2 | Projects hierarchy | **Flat-to-shallow** (Project → Task + optional Milestone) |
| 3 | Personal Goals | **Split**: Chelleh for streaks + Personal Projects for milestone goals |
| 4 | Private Notes encryption | **AES-256-GCM + BiometricPrompt**; titles in FTS, bodies excluded |
| 5 | MVP Scope | **Aggressively pruned**: Core MVP = 7 items; Phase 7+ explicitly deferred |

### Status

**RESOLVED** — Four Product Gate deliverables completed. PD-001/PD-009 merged with typed FKs; PD-006 phase-gating clarified; `tooling/verify.sh` PASS; committed and pushed.

---

## FEEDBACK-005 — Phase 6 Slice 1 Foundation & Design System

**Date:** 2026-10-15  
**Phase:** 6 — Slice 1 Foundation & Design System  
**Status:** IN_PROGRESS

### Findings

| # | Area | Finding | Severity |
|---|------|---------|----------|
| 1 | HamSheet | Drag handle, surface color mapping, IME padding incomplete per spec | HIGH |
| 2 | HamSkeleton | Shimmer uses alpha pulse instead of gradient brush; colors use surfaceVariant instead of surfaceContainer/surfaceContainerHigh; missing helper composables | HIGH |

### Resolved Owner Questions
- None

### Status

RESOLVED — HamSheet and HamSkeleton enhancements complete. All components match specifications and verify.sh exits 0.

---

## FEEDBACK-006 — Phase 6 Slice 2 Navigation Shell & Today Hub

**Date:** 2026-10-15  
**Phase:** 6 — Slice 2 Navigation Shell & Today Hub  
**Status:** IN_PROGRESS

### Findings

| # | Area | Finding | Severity |
|---|------|---------|----------|
| 1 | Navigation Shell | BUG-003 resolved: removed Timetable tab (5→4 tabs), child route trapping via popUpTo(startDestinationId) with saveState | HIGH |
| 2 | Navigation Shell | BUG-004 resolved: tab selection highlight now uses hierarchy matching (currentDestination?.hierarchy?.any { it.route == tab.route }) | HIGH |
| 3 | Today Hub | Domain switcher chips (All, Study, Work, Personal) using HamChip variant Action per UXD-001 | MEDIUM |
| 4 | Today Hub | Quick Action Bar with "چیدن برنامه هفته" using HamButton Primary navigating to weekly plan generation | MEDIUM |
| 5 | Today Hub | Habit/Chelleh Card using HamCard with read-only on launch (respecting BUG-005/TD-003) | MEDIUM |
| 6 | Today Hub | Loading states with HamSkeletonCard and HamSkeletonLine during initial data fetch | MEDIUM |
| 7 | Today Hub | Empty states with icon, text, and action button for timeline, deadlines, and habit sections | MEDIUM |
| 8 | Today Hub | FAB/Quick Add for Fast Capture using HamButton Primary | MEDIUM |
| 8 | Strings | All user-facing Persian strings defined in res/values/strings.xml | LOW |

### Resolved Owner Questions
- None

### Status

**IN_PROGRESS** — Navigation Shell (4 tabs, BUG-003/004 fixed) and Today Hub (domain switcher, quick action bar, habit/chellah card, skeletons, empty states, FAB) implemented. `tooling/verify.sh` pending.

---

## FEEDBACK-003 — Phase 3 UX/IA Review

**Date:** 2026-10-14  
**Phase:** 3 — UX / Information Architecture  
**Status:** RESOLVED  
**Reviewer:** AI session (acting as phase gatekeeper)

### Findings

| # | Area | Finding | Severity | Evidence |
|---|------|---------|----------|----------|
| 1 | Information Architecture | Global nav (4-item bottom nav + domain switcher), screen hierarchy (4 hubs + verticals), navigation graph with backstack rules, deep links, domain switcher behavior | HIGH | `docs/03-ux/INFORMATION_ARCHITECTURE.md` |
| 2 | User Flows | 5 core flows (Daily Planning, Fast Capture, Work Project/Meeting, Study Session, Habit Check-in) with entry/trigger/interaction/feedback/exit states | HIGH | `docs/03-ux/USER_FLOWS.md` |
| 3 | UX Contract | Navigation, State Feedback, Modal/Sheet, Form/Input, Accessibility, RTL contracts — all binding | HIGH | `docs/03-ux/UX_CONTRACT.md` |
| 4 | UX Decisions | 11 binding UX decisions (UXD-001..UXD-011) with traceability matrix; Bug-003/004/008/011 resolved at contract level | HIGH | `docs/03-ux/UX_DECISIONS.md` |
| 4 | Governance | `DECISIONS.md` extended with 11 UX decisions (DECISION-013..023). `FEEDBACK_LOG.md` updated with this entry. | MEDIUM | `DECISIONS.md`, `FEEDBACK_LOG.md` |
| 5 | Baseline Bugs Resolved at Contract | BUG-003 (More tab), BUG-004 (tab selection), BUG-008 (loading), BUG-011 (sheets), Accessibility, RTL — all addressed in contracts | HIGH | `docs/03-ux/UX_CONTRACT.md`, `UX_DECISIONS.md` |

### Status

**RESOLVED** — Four UX Gate deliverables completed. 11 UX decisions recorded (UXD-001..UXD-011). Baseline bugs addressed at contract level. `tooling/verify.sh` PASS. Committed and pushed.
## FEEDBACK-007 — Phase 6 Slices 4–6 (Completion Session)

**Date:** 2026-10-31  
**Phase:** 6 — Slices 4 (Work Domain), 5 (Study & Personal), 6 (AI & Polish)  
**Status:** COMPLETED (JVM/host evidence; device checklist open)

### What shipped

| Slice | Highlights | JVM evidence |
|---|---|---|
| 4 | Schema v8 + `MIGRATION_7_8`; `WorkRepository` + 3 services (forward-only lifecycle, frozen ARCHIVED, Persian errors); AES-256-GCM action items (`NoteCrypto`, Keystore key provider); Work UI (list + 4-tab detail + milestone picker + note editor with «استخراج از متن»); backup v7 with FK sanity; `BackupParser` extracted pure-JVM | 19 work + 7 backup tests; `8.json` byte-matched to the migration SQL |
| 5 | BUG-005 cold-start read-only + lazy Today projection + persist-on-detail/nudge; `NoteRepository` + private-notes UI (seal-on-create, keep-when-unchanged, fail-closed decrypt) | 3 chelleh-lazy + 6 note tests |
| 6 | BUG-016 suggestions cap; BUG-015/025 verifyLocalModel + real SHA threading + MISSING banner; BUG-018 loopback-only WebRemote + adb-reverse UX; BUG-014 CourseService/HabitService boundary; Today NL modal; BriefingService «خلاصه امروز» card | 2 retention + 6 verify + 2 loopback + 4 service + 3 briefing tests |

**Totals:** 637 → **689 unit tests, 0 failures**; `audit_strings` 0; AppClock grep clean;
debug + release (R8) builds green; `check_16kb_alignment` PASS.

### Deviations (reported, not silently decided)

1. Slice 3's shipped schema was leaner than the DATA_MODEL v7 plan — resolved by DECISION-024 (one MIGRATION_7_8).
2. Cascade delete is not JVM-tested (no Robolectric) — pinned by the androidTest FK assertions + owner connected run.
3. `settings.webremoteTokenHash` stays reserved NULL (DECISION-027).
4. `BackupParser` was extracted from `BackupService` (pure JVM) to make the v7 FK rules unit-testable.

### Owner device checklist (cannot run in this session)

Install debug+release, 0-FATAL logcat, `migrate7To8` connected test with
`pretest_backup.sh backup` BEFORE / `restore-if-wiped` AFTER, RTL walk +
fontScale 130% on Work/Notes/briefing surfaces, real quick-add golden paths,
WebRemote over `adb reverse` (and a phone-browser Wi‑Fi attempt must FAIL).

---
