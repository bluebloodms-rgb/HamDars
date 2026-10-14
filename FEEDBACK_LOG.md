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