# HamDars — Feedback Log

Session exit reviews, owner decisions, and retrospectives. One entry per phase close-out.

---

## Phase 5 — Technical Gate Exit Review (2026-10-14)

**Acceptance:** all 5 deliverables green, verify.sh exit 0, gates PASS.

**Deliverables created:**
- docs/05-tech/ARCHITECTURE.md — package arch, layer boundaries, security
- docs/05-tech/DATA_MODEL.md — unified task schema, work entities, migration v6→v7
- docs/05-tech/DOMAIN_MODEL.md — domain contracts, startup idempotency, model lifecycle
- docs/05-tech/TECH_DECISIONS.md — TD-001..TD-010
- docs/05-tech/IMPLEMENTATION_PLAN.md — 6 vertical slices for Phase 6

**Key architectural decisions:**
- Unified tasks with domain enum + typed FKs (PD-001/DECISION-004)
- Read-only startup with lazy Chelleh eval (BUG-005/PD-007)
- Service mutation invariant enforced (BUG-014/PD-008)
- Private Notes AES-256-GCM (PD-010)
- WebRemote localhost + Bearer token (BUG-018/PD-005)
- ai_suggestions FIFO cap 100 (BUG-016)
- pretest_backup.sh covers files/models + recovery/backup (BUG-024/027)

**Migration:** v6→v7 non-destructive, zero data loss across 15 baseline tables.

**Next Phase gate:** Phase 6 — Slice 1 Foundation & Design System

---

## Phase 4 — Visual Gate Exit Review (2026-10-14)

**Acceptance:** all 5 deliverables green, verify.sh exit 0, gates PASS.

**Deliverables created:**
- docs/04-visual/VISUAL_DESIGN.md — visual design specification
- docs/04-visual/DESIGN_SYSTEM.md — design system tokens + component states
- docs/04-visual/SCREEN_INVENTORY.md — screen inventory with mockup references
- docs/04-visual/DOMAIN_ACCENTS.md — domain accent palette + WCAG verification
- docs/04-visual/TLDRAW_BOARD.md — tldraw board reference

**Domain accents:** Study=primary(#315A4A), Personal=tertiary(#6C657A), Work=slate-indigo(#3A4F6A/#7BA8D4) — additive only, no core theme changes.

**RTL walk:** documented per-screen (mirrors audit GAP-4 walk), no new code changes.

**130% font scale:** verification step inside mandated per-screen loop (GAP-5).

**No new dependencies:** zero new libraries; tldraw via MCP only.

**GAP mapping:** GAP-1..GAP-5 from audit all resolved or documented as non-blocking.

**Next Phase gate:** Phase 5 — Implementation Handoff

---

## Phase 1 — Deep Audit Exit Review (2026-10-13)

**Acceptance:** all criteria met, gates green, push complete.

**Key outcomes:**
- AUDIT.md: 12 Phase-0 unknowns resolved/quantified/blocked
- BUG_TRIAGE.md: 21 bugs triaged (1 CLOSED, 20 OPEN), 5 new Phase-1 findings (BUG-024–028)
- BUG-001 fixed: weekly planner no longer destroys past-day plans; regression tests + on-device verification
- V4.5 gate: budget raised to 150ms asserted average (hardware floor accepted)
- New gold export: hamdars-backup-2026-10-08.json (v6, 24.7 KB) — device data richer than 09-25 gold
- AI key cleanup + reboot round-trip: PASS (key deleted, consent reset, mode LOCAL→REMOTE, reboot verified)
- Gateway 401: owner key entered, «آزمون اتصال» → 401 Invalid API key; root cause proven server-side (free-tier 403, paid 402)
- STATUS_FOR_REVIEW.md regenerated, git diff inspected, TEST_REPORT Phase 1 appended

**Owner calls executed:** AI key cleanup (unlock), gateway key replacement (51 chars), funding decision for jev-1.13

**Incidents logged:** pretest_backup.sh covers databases/ only (filesDir model wiped), tmp-scan needs filesDir fallback, /tmp backups die on reboot, /sdcard/Download raw read EACCES

**Next:** Phase 2 — Spec Finalization

---

## B-phase Close-out (2026-09-28)

**Acceptance:** all 5 work items done, verify.sh PASS, push complete.

**Deliverables:**
- B-brief-1: chat screen vs 18-chat.html — bubble tail fixed (TOP not BOTTOM), mode chip 130% wrap fixed
- B-brief-2: GAP-1 badge «پیشنهاد هم‌درس», GAP-2 selected row dual check marks
- B-brief-3: modal confirmation inherits chat grid (DECISIONS §13), 48dp min height fixed
- B-brief-4: fontScale 130% sweep across 5 tab roots — 2 real fixes, 6 false positives resolved
- B-brief-5: regression 606/606, both builds, 16 KB alignment, 0 FATAL, tab-storm 60 transitions

**Data incident (closed 2026-09-29):** Two 25-min POMODORO rows + one task written to owner's real data during unattended work phase. Fixed structurally: StudyLogGate.kt makes DEBUG build refuse background work-phase writes with loud warning. STUDYLOG_COUNT broadcast now answers "did this process write anything?" in one command.

**Gates:** unit 629/629, audit 0, R8 green, 16 KB aligned, 0 FATAL, owner data unchanged

---

## Agentic AI Round 1 Close-out (2026-09-27)

**Acceptance:** Phases 1-3 done, verify.sh PASS, push complete.

**Phase 1 (AI-settings deltas vs 19-ai-settings.html):** search box, radio selection, refresh action, recommended badge, proxy sub-screen with «آزمون اتصال», settings-list layout. RTL walk + side-by-side vs mockup.

**Phase 2 (Multi-clause QuickAdd stacked drafts):** DraftPreview renders all parsed intents (cap 4), checkboxes default checked, one confirm = one transaction, rollback on any failure.

**Phase 3 (B17 16 KB alignment):** AGP 8.2.2 → 8.5.2, wrapper 8.5 → 8.7, targetSdk 34 → 35, edge-to-edge insets review. All .so offsets %16384==0 verified. Full regression: unit suite, both builds, 4 golden paths, tab-storm, fresh reinstall NO 16 KB dialog.

**Decisions recorded:** zero new deps (okhttp/serialization absent), no Room migration/backup v6 bump, chat REMOTE-only (local 43.3s/turn), voice dropped (no foundation + Google streaming), chat UI blocked on mockup (arrived as 18-chat.html).

**Deferred:** C2 ai_memory (schema change), D3 9Router (schema change), BUG-002/003/018 fixes, RTL-walk checkbox, LAN-cleartext/latency items.

**Gates:** unit 537/537, audit 0, R8 green, 16 KB aligned, 0 FATAL, both mockup states rendered on device

---

## Phase 0 — Baseline Close-out (2026-09-25)

**Acceptance:** recovery complete, repo reconciled, gold backup secured, gates green.

**Recovery actions:**
- R0: Phone secured (SM-A546E, Android 16), APKs pulled, UI-automation backup export (GOLD v6), DB pulled (schema v6, 23 tables, vocab shipped)
- R1: Environment bootstrap (JDK17, SDK, mirrors untouched)
- R2: Repo recovery (HEAD 433748b, clean + in sync)
- R3: Code verification (163/163 unit green, audit 0, backup v6 imports directly — local importer already v6)
- R4: Gap analysis → RECOVERY_REPORT.md, STOP (no re-implementation without owner specs)

**Integration:** Two lineages merged (local 4 days unpushed + remote 8 commits). INTEGRATION_REPORT.md documents the fork and merge. Master == origin/master after push.

**Standing rules established:** AGENTS.md created from lessons learned (AppClock only now(), services-only writes, NEVER connectedAndroidTest/pm clear/uninstall until data secured, backup-before-destructive, timer guard).

**Gold backup:** hamdars-backup-2026-09-25.json (v6, 2 courses/4 sessions/1 task/2 decks/5 cards) — secured in recovery/backup/

**Gates:** unit 163/163, audit 0, build green, AppClock grep 0