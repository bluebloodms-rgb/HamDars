# Phase 5 — Technical Architecture & Data Model Plan

**Owner:** implementation agent
**Phase:** 5 (Technical Gate)
**Depends on:** Phase 4 Visual Gate complete (`dc7ea54`)
**Entrance criteria:** All 5 Phase 4 deliverables exist and grounded in audited design package; `verify.sh` PASS; gates green.

---

## Goal

Author the five mandatory Technical Gate deliverables in `docs/05-tech/` — zero implementation code in `app/src/main`. This is the authoritative technical blueprint for Phase 6 incremental implementation.

---

## Acceptance Criteria — Phase 5 Done When ALL Hold

1. `docs/05-tech/` exists with 5 deliverables:
   - **ARCHITECTURE.md** — package architecture, layer boundaries, service invariants, UI state contract, security & WebRemote
   - **DATA_MODEL.md** — unified task schema, work entities, private notes encryption, Room migration plan (v6→v7), eviction/cleanup
   - **DOMAIN_MODEL.md** — Kotlin data class contracts, enums (`TaskDomain`, `ProjectStatus`, `Priority`), repository interfaces, startup idempotency contract, model lifecycle
   - **TECH_DECISIONS.md** — binding technical decisions (TD-001..TD-XXX) covering DB migrations, repository architecture, encryption, test safety
   - **IMPLEMENTATION_PLAN.md** — 6 vertical slices for Phase 6, independently buildable/testable
2. Root `DECISIONS.md` synchronized with Phase 4 decisions (DECISIONS 14–18)
3. Root `FEEDBACK_LOG.md` updated with Phase 5 entry
4. `bash tooling/verify.sh` exits 0
5. Commit: `docs(tech): establish phase 5 technical architecture, data model, and implementation plan`

---

## Work Items (Commit Order)

### 5.0 Append Phase 5 instruction list to `docs/TODO.md` + commit

- Commit message: `docs(todo): append Phase 5 technical gate instruction list`

### 5.1 Author `docs/05-tech/ARCHITECTURE.md`

**Contents:**

1. **Package Architecture**
   - Domains: `study`, `work`, `personal` (feature packages under each)
   - Shared systems: `task`, `note`, `calendar`, `habit`, `focus`, `ai`
   - Cross-cutting: `core` (time, model, format, plan, pomodoro, srs, chelleh, report)
   - DI modules: `AppModule`, `AiModule`, plus per-domain modules
   - Reference: current structure in `app/src/main/java/com/hamdars/app/`

2. **Layer Boundaries & Invariants**
   - **Repository Layer** (fulfills PD-006):
     - Specification: `TaskRepository`, `CourseRepository`, `HabitRepository`, `PlanRepository`, `ChellehRepository`, `VocabRepository`, `WorkRepository`, `NoteRepository`, `AiRepository`, `SettingsRepository`
     - Each repository wraps DAOs; no DAO exposed above this layer
     - Coroutine-safe, main-safety via IO dispatcher
   - **Service Invariant** (fulfills BUG-014 / PD-008):
     - All mutations route through Services / Repositories
     - Direct DAO access by WebRemote, AI agents, or any external caller is **forbidden**
     - Existing 9 WebRemote DAO call sites must be refactored to Service calls
   - **UI State Contract**:
     - MVI/MVVM ViewModels emit immutable `UiState` sealed classes
     - Single-time events via `SharedFlow` / `Channel` (no `LiveData` events)
     - Loading / Empty / Error / Success states explicit
   - **Security & WebRemote** (fulfills PD-005 / BUG-018):
     - Server socket bound to `127.0.0.1` only (never `0.0.0.0`)
     - All endpoints require `Authorization: Bearer <token>` header
     - Token stored in `EncryptedSharedPreferences` ("hamdars_webremote")
     - Unauthenticated LAN wildcard endpoints rejected at startup

3. **Dependency Rules**
   - `ui` depends on `domain` + `data` (via Repository interfaces)
   - `domain` has **zero** dependencies on `data` or `ui`
   - `data` (Repository impls) depends on `domain` + Room
   - `core` is leaf (no deps on features)

### 5.2 Author `docs/05-tech/DATA_MODEL.md`

**Contents:**

1. **Unified Task Schema** (fulfills PD-001 / DECISION-004)
   - Exact SQL DDL for `tasks` table with:
     - `domain` enum column (`STUDY` | `WORK` | `PERSONAL`) NOT NULL DEFAULT 'PERSONAL'
     - Nullable typed FKs: `courseId` (study), `projectId` (work), `milestoneId` (work) with `ON DELETE SET NULL`
     - Indexes: `(domain, status)`, `(domain, dueAt)`, `(courseId)`, `(projectId)`, `(milestoneId)`
   - Room entity changes: add `domain`, `projectId`, `milestoneId` fields to `Task` entity

2. **New Work Entities**
   - `work_projects`: id, name, description, status (ACTIVE/ARCHIVED/COMPLETED), color, startDate, endDate, createdAt
   - `milestones`: id, projectId (FK CASCADE), name, targetDate, status, createdAt
   - `meeting_notes`: id, projectId (FK SET NULL), title, content, createdAt, actionItemsJson (encrypted)

3. **Private Notes Schema** (fulfills PD-010)
   - `notes`: id, domain, ownerEntity (task/project/milestone/null), title, payloadEncrypted (BLOB), nonce (BLOB), createdAt, updatedAt, isPrivate BOOL
   - AES-256-GCM spec: key derived from EncryptedSharedPreferences master key, per-note random nonce

4. **Room Migration Plan** (v6 → v7)
   - **Target schema version: 7** (exportSchema = true)
   - Migration steps (non-destructive, zero data loss across all 15 existing baseline tables):
     - ALTER `tasks` ADD COLUMN `domain` TEXT NOT NULL DEFAULT 'PERSONAL'
     - ALTER `tasks` ADD COLUMN `projectId` INTEGER
     - ALTER `tasks` ADD COLUMN `milestoneId` INTEGER
     - CREATE INDEX `index_tasks_domain_status` ON `tasks` (`domain`, `status`)
     - CREATE INDEX `index_tasks_domain_dueAt` ON `tasks` (`domain`, `dueAt`)
     - CREATE INDEX `index_tasks_projectId` ON `tasks` (`projectId`)
     - CREATE INDEX `index_tasks_milestoneId` ON `tasks` (`milestoneId`)
     - CREATE TABLE `work_projects` (...)
     - CREATE TABLE `milestones` (... FK projectId CASCADE ...)
     - CREATE TABLE `meeting_notes` (... FK projectId SET NULL ...)
     - CREATE TABLE `notes` (...)
     - ALTER TABLE `ai_local_model` ADD COLUMN `fileExists` INTEGER NOT NULL DEFAULT 1 (for BUG-015/025)
     - ALTER TABLE `settings` ADD COLUMN `webremoteTokenHash` TEXT (for BUG-018)

5. **Eviction & Cleanup** (fulfills BUG-016)
   - `ai_suggestions` capped at 100 rows
   - FIFO eviction in `AiRepository.insertSuggestion()` via `DELETE FROM ai_suggestions WHERE id IN (SELECT id FROM ai_suggestions ORDER BY createdAt ASC LIMIT ?)` with bound parameter
   - Mirror `ai_history` retention pattern (HISTORY_KEEP=100)

### 5.3 Author `docs/05-tech/DOMAIN_MODEL.md`

**Contents:**

1. **Kotlin Domain Contracts**
   - Enums: `TaskDomain { STUDY, WORK, PERSONAL }`, `ProjectStatus { ACTIVE, ARCHIVED, COMPLETED }`, `NoteVisibility { PRIVATE, SHARED }`, reuse existing `TaskType`, `TaskPriority`, `TaskStatus`, `PlanSource`, `StudySource`, `ChellehMetric`, `BiteKind`, `ChellehStatus`, `GrowthStatus`
   - Data classes: `Task` (extended), `WorkProject`, `Milestone`, `MeetingNote`, `Note` (with `isPrivate`, `encryptedPayload`), `AiSuggestion` (cap 100), `AiLocalModel` (add `fileExists`)
   - Repository interfaces (suspend fns): `TaskRepository`, `WorkRepository`, `NoteRepository`, `AiRepository`, etc.

2. **Startup Idempotency Contract** (fixes BUG-005 / PD-007)
   - Architectural rule: **App launch must be strictly read-only** — no DB writes during startup
   - Chelleh/habit evaluation on launch:
     - Compute missed days / failures **lazily in memory** for UI projection only
     - Persist evaluations **only** on explicit user interaction (check-in, refresh tap, manual trigger)
     - No `ChellehEngine.evaluateAll()` or similar in `Application.onCreate()`, `Hilt` module init, or `MainActivity` startup path

3. **Model Lifecycle: AI Local Model** (fixes BUG-015 / 025)
   - At startup, `AiRepository.verifyLocalModel()`:
     - Check `files/models/<fileName>` exists on disk
     - Verify non-empty SHA-256 matches `expectedSha256`
     - If absent/mismatch: transition `AiLocalModel.status` to `MISSING`
     - Prompt re-seeding via `AI_SEED_MODEL` broadcast
   - Prevents bogus `READY` states after file deletion / process death

### 5.4 Author `docs/05-tech/TECH_DECISIONS.md`

**Contents:** Binding technical decisions (format per `docs/design/DECISIONS.md`)

- **TD-001** Database migration strategy: v6→v7 non-destructive, zero data loss, exportSchema=true
- **TD-002** Repository architecture: all DAOs wrapped, no DAO exposed above Repository layer (PD-006)
- **TD-003** Service mutation invariant: all writes through Services/Repositories (BUG-014 / PD-008)
- **TD-004** Encryption primitives: AES-256-GCM for Private Notes payloads, keys from EncryptedSharedPreferences master key
- **TD-005** WebRemote binding: localhost-only, Bearer token auth (BUG-018 / PD-005)
- **TD-006** Startup idempotency: read-only launch, lazy eval projection (BUG-005 / PD-007)
- **TD-007** AI model lifecycle: file integrity check at startup, MISSING transition (BUG-015 / 025)
- **TD-008** ai_suggestions retention: FIFO cap 100 rows (BUG-016)
- **TD-009** Test safety tooling (BUG-024 / BUG-027): `pretest_backup.sh` snapshots `databases/` **and** `files/models/`; persistent snapshots in gitignored `recovery/backup/`; `/tmp` prohibited for durable backups
- **TD-010** Domain task routing: `domain` column routes to typed FKs (`courseId`/`projectId`/`milestoneId`)

### 5.5 Author `docs/05-tech/IMPLEMENTATION_PLAN.md`

**Contents:** 6 Vertical Slices for Phase 6 (from AI_HANDOFF.md §8)

| Slice | Scope | Buildable Artifact | Testable |
|-------|-------|-------------------|----------|
| **1. Foundation & Design System** | Tokens, `HamTheme`, `HamSheet`, `HamSkeleton`, `HamButton`, `HamCard`, `HamMarginRule`, `HamProgressRing`, `HamChip` | Debug APK + unit tests | Unit: token mapping, component render |
| **2. Navigation Shell & Hub** | 4-tab bottom nav, backstack popping contract, Today Hub UI with margin rule + hero + rings | Debug APK + UI tests | UI: nav, backstack, RTL, fontScale 130% |
| **3. Unified Data Layer & Tasks** | Room migration v6→v7, unified `TaskRepository`, Task UI with domain filtering (Study/Work/Personal chips) | Debug APK + unit + integration | Unit: repo, migration; UI: filter, create |
| **4. Work Domain** | `WorkProject`, `Milestone`, `MeetingNote` entities + Repos + UI (list, detail, action items) | Debug APK | Unit: work repos; UI: project CRUD |
| **5. Study & Personal Verticals** | Course/Exam preservation, Chelleh idempotency fix (BUG-005), Private Notes encryption (AES-256-GCM) | Debug APK | Unit: chelleh lazy eval, note encryption |
| **6. AI Integration & Polish** | Local NL parsing modal, daily briefing, WebRemote security lock (BUG-018), AI model lifecycle (BUG-015/025) | Release APK | Unit: NL parser, briefing; UI: modal, WebRemote auth |

- Each slice: independent `:app:assembleDebug`, `:app:testDebugUnitTest`, device verification
- Dependencies: Slice N builds on Slice N-1
- Backstack contract: pop to root on tab reselection, preserve scroll state

### 5.6 Synchronize root governance files

- **`DECISIONS.md`**: Add Phase 4 decisions 14–18 (domain accents additive, RTL walk precedent, 130% font scale, modal confirmation inheritance, zero new deps)
- **`FEEDBACK_LOG.md`**: Add Phase 5 entry (see template below)
- Remove any duplicate/stray logs in subdirectories (e.g., `docs/design/FEEDBACK_LOG.md` if exists)

### 5.7 Run `bash tooling/verify.sh`; confirm PASS

### 5.8 Commit + push

---

## Template — FEEDBACK_LOG.md Phase 5 Entry

```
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
```

---

## Risks & Mitigations

| Risk | Mitigation |
|------|------------|
| Migration v6→v7 breaks on-device data | Room `validateMigration()` in unit tests; pretest_backup.sh before any connected test |
| WebRemote localhost binding breaks LAN dev | Document `adb reverse` tunnel workflow; no fallback to 0.0.0.0 |
| Private Notes encryption key loss | Key never in backup; derive from Keystore-backed master key; re-seed on reinstall |
| ai_suggestions cap loses recent suggestions | FIFO eviction = oldest first; 100-row cap preserves recency; configurable if needed |
| Startup idempotency breaks existing habit streaks | Lazy projection shows correct UI; explicit check-in persists; test with ChellehServiceTest |

---

## Dependencies Already Satisfied (from Phase 4)

- Design package audited at `docs/design/DESIGN_PACKAGE_AUDIT.md`
- 19 mockup reference PNGs at `docs/design/reference/`
- Phase 4 deliverables complete: `docs/04-visual/` (5 files)
- `DECISIONS.md` has 13 documented decisions + Phase 4 decisions 14–18 to add
- `FEEDBACK_LOG.md` exists with Phase 0–4 entries
- `audit_strings.py` discipline verified: 0 violations
- AppClock is the only source of `now()` — confirmed via grep
- Services-only writes pattern observed (TaskService, PlanService, etc.)

---

## Success Path Summary

1. Append Phase 5 instruction list to TODO.md + commit
2. Create `docs/05-tech/` + 5 deliverable files
3. Update root `DECISIONS.md` with decisions 14–18
4. Update root `FEEDBACK_LOG.md` with Phase 5 exit review
5. Run `verify.sh` → exit 0
6. Commit + push all changes