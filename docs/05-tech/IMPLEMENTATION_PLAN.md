# HamDars — Implementation Plan (Phase 5 → Phase 6)

**Phase:** 5 Technical Gate
**Deliverable:** 6 Vertical Slices for Phase 6 Implementation
**Source:** `AI_HANDOFF.md` §8, Phase 5 plan §5.5

---

## Phase 6 Vertical Slices

Each slice is **independently buildable and testable**:
- `:app:assembleDebug` succeeds
- `:app:testDebugUnitTest` passes
- Device verification on real hardware
- Dependencies: Slice N builds on Slice N-1

| Slice | Scope | Buildable Artifact | Testable |
|-------|-------|-------------------|----------|
| **1. Foundation & Design System** | Tokens, `HamTheme`, `HamSheet`, `HamSkeleton`, `HamButton`, `HamCard`, `HamMarginRule`, `HamProgressRing`, `HamChip` | Debug APK + unit tests | Unit: token mapping, component render |
| **2. Navigation Shell & Hub** | 4-tab bottom nav, backstack popping contract, Today Hub UI with margin rule + hero + rings | Debug APK + UI tests | UI: nav, backstack, RTL, fontScale 130% |
| **3. Unified Data Layer & Tasks** | Room migration v6→v7, unified `TaskRepository`, Task UI with domain filtering (Study/Work/Personal chips) | Debug APK + unit + integration | Unit: repo, migration; UI: filter, create |
| **4. Work Domain** | `WorkProject`, `Milestone`, `MeetingNote` entities + Repos + UI (list, detail, action items) | Debug APK | Unit: work repos; UI: project CRUD |
| **5. Study & Personal Verticals** | Course/Exam preservation, Chelleh idempotency fix (BUG-005), Private Notes encryption (AES-256-GCM) | Debug APK | Unit: chelleh lazy eval, note encryption |
| **6. AI Integration & Polish** | Local NL parsing modal, daily briefing, WebRemote security lock (BUG-018), AI model lifecycle (BUG-015/025) | Release APK | Unit: NL parser, briefing; UI: modal, WebRemote auth |

---

## Slice 1: Foundation & Design System

**Goal:** Establish the complete design system as a standalone, reusable kit.

### Deliverables
- `HamTheme` — Material3 theme with domain-aware color roles (Study=primary, Personal=tertiary, Work=slate-indigo)
- `HamSheet` — Bottom sheet with drag handle, configurable peek height, RTL-aware
- `HamSkeleton` — Shimmer placeholders for all content types
- `HamButton` — Primary, Secondary, Tertiary, Outlined, Text variants; loading state
- `HamCard` — Elevated, Outlined, Filled; consistent padding/radius
- `HamMarginRule` — Vertical rhythm spacer (8dp base, 16dp section, 24dp screen)
- `HamProgressRing` — Circular progress with RTL fill direction (Canvas, not inherited)
- `HamChip` — Filter, Input, Choice, Action variants; domain accent aware

### Technical Tasks
1. Create `ui/kit/ham/` package structure
2. Define design tokens in `Tokens.kt` (colors, type, spacing, shape, elevation, motion)
3. Implement each component with `@Preview` entries
4. RTL verification: every component tested in forced RTL layout
5. Font scale 130% verification: no clipping, wrapping acceptable
6. Dark mode: all tokens defined for both themes
7. Unit tests: token resolution, component measurement

### Acceptance
- `HamGalleryScreen` renders all components in both themes, RTL, 130% font scale
- Zero `audit_strings.py` violations
- 100% unit test coverage on token utilities

---

## Slice 2: Navigation Shell & Hub

**Goal:** 4-tab bottom navigation with Today Hub as the central dashboard.

### Deliverables
- `HamdarsNavApp` — Scaffold with 4-tab bottom nav (Today, Tasks, Calendar, More)
- Backstack contract: tab reselection → pop to root, preserve scroll state
- Today Hub screen with:
  - Margin rule (start-side vertical line, RTL-aware)
  - Hero section (greeting, date, progress rings)
  - Timeline (sessions, fixed blocks, plan chunks)
  - Deadline cards (countdown, overdue highlighting)
  - Growth habit quick-check chips
  - Quick-add FAB (extended, Persian label)

### Technical Tasks
1. Refactor `HamdarsNavApp.kt` to use `HamTheme` and design kit
2. Implement backstack popping: `popUpTo(startDestination) { saveState = true }` + `launchSingleTop = true` + `restoreState = true`
3. Today screen: compose from design kit components
4. RTL walk: margin rule right edge, FAB bottom-left (physical), progress rings RTL fill, bubble sides (user-right, AI-left), action card grid primary rightmost
5. Font scale 130% sweep on Today screen
6. Shared-axis transitions (200ms, M3 easing, RTL-flipped)

### Acceptance
- All 4 tabs navigable, backstack contract verified
- Today screen matches `1-today.html` mockup side-by-side
- RTL walk documented per-screen (elements checked named in commit)
- 0 FATAL on device, both builds green

---

## Slice 3: Unified Data Layer & Tasks

**Goal:** Room migration v6→v7 + unified TaskRepository + Task UI with domain filtering.

### Deliverables
- Room migration `MIGRATION_6_7` (v6→v7) with schema export
- `TaskRepository` interface + implementation
- `TaskService` extended with `domain`, `projectId`, `milestoneId`
- Task UI: domain filter chips (Study / Work / Personal), create/edit forms with domain-aware FK fields
- Migration test validating v6→v7 on device data

### Technical Tasks
1. Add `TaskDomain` enum to `Enums.kt`
2. Extend `Task` entity with `domain`, `projectId`, `milestoneId`
3. Write `MIGRATION_6_7` in `Migrations.kt` (see `DATA_MODEL.md` §4)
4. Register migration in `HamdarsDatabase` (version = 7)
5. Generate schema `7.json` via `:app:assembleDebug`
6. Implement `TaskRepository` + `TaskRepositoryImpl`
7. Extend `TaskService.createTask/updateTask` to handle domain routing
8. Build Task UI: filter chips, domain-aware create form
9. Unit test: `MigrationTest` with `validateMigration = true`
10. Integration test: create tasks in all 3 domains, verify FKs

### Acceptance
- Migration passes `validateMigration()` on 15-table baseline
- Task create/edit works for all 3 domains
- Domain filter chips correctly filter list
- Unit tests: repo, migration, service validation
- `audit_strings.py` exit 0

---

## Slice 4: Work Domain

**Goal:** Complete Work domain — projects, milestones, meeting notes, action items.

### Deliverables
- Entities: `WorkProject`, `Milestone`, `MeetingNote` (Room + domain)
- Repositories: `WorkRepository` + impl
- Services: `WorkProjectService`, `MilestoneService`, `MeetingNoteService`
- UI: Project list, Project detail (tabs: Overview, Tasks, Milestones, Notes), Meeting note editor with action items

### Technical Tasks
1. Add Room entities + DAOs for `work_projects`, `milestones`, `meeting_notes`
2. Include in `MIGRATION_6_7` (see `DATA_MODEL.md` §2)
3. Implement `WorkRepository` + `WorkRepositoryImpl`
4. Implement services with validation (project status transitions, milestone CASCADE delete)
5. Build Work UI screens:
   - Project list (filter by status: Active/Archived/Completed)
   - Project detail with tabbed navigation
   - Milestone CRUD in project detail
   - Meeting note editor (markdown-ish plain text, action items extracted)
6. Action items: stored as encrypted JSON in `meeting_notes.actionItemsJson`
7. Unit tests: work repos, service validation, cascade delete
8. UI tests: project CRUD flow

### Acceptance
- Full Work domain CRUD functional
- Meeting note action items encrypt/decrypt correctly
- Milestone CASCADE delete verified
- Project status transitions enforce rules (ACTIVE → COMPLETED → ARCHIVED)

---

## Slice 5: Study & Personal Verticals

**Goal:** Preserve Course/Exam functionality, fix Chelleh idempotency (BUG-005), implement Private Notes encryption.

### Deliverables
- Course/Exam screens preserved (no redesign)
- Chelleh lazy evaluation (startup read-only, persist on explicit action)
- Private Notes: `NoteRepository`, encryption, UI (create, view, lock)
- `StudyLogGate` pattern applied to Chelleh evaluation

### Technical Tasks
1. **Chelleh Idempotency Fix (BUG-005):**
   - Remove `ChellehService.evaluateAll()` from startup paths
   - Add `ChellehRepository.computeEvaluation(habitId)` for lazy projection
   - ViewModels consume lazy result for UI only
   - Persist only in `checkIn()`, `graceBackfill()`, manual refresh, midnight alarm
   - Unit test: `ChellehServiceTest` verifies no writes on launch

2. **Private Notes (AES-256-GCM):**
   - Add `Note` entity + `NoteDao` + `NoteRepository`
   - Encryption helper reusing `ApiKeyStore` pattern (`hamdars_notes_keys` prefs)
   - UI: Note list (filter by domain), create/edit with lock toggle
   - Biometric unlock option for `isPrivate = true` notes

3. **Course/Exam Preservation:**
   - No changes to Course/Session/Exam entities
   - UI screens unchanged (visual polish only in Slice 1/2)

### Acceptance
- Chelleh evaluation: no DB writes on cold start (verified via `STUDYLOG_COUNT` pattern)
- Private notes: encrypt/decrypt round-trip, biometric unlock works
- Unit tests: lazy eval, encryption, biometric flow (mocked)
- Existing Course/Exam flows untouched

---

## Slice 6: AI Integration & Polish

**Goal:** Local NL parsing modal, daily briefing, WebRemote security, AI model lifecycle.

### Deliverables
- Local NL parsing modal (EnhancedPersianParser, no AI required)
- Daily briefing generation (local + remote)
- WebRemote: localhost-only, Bearer token, fail-closed
- AI local model: startup integrity check, MISSING state, re-seeding
- Release APK build with R8, 16KB alignment

### Technical Tasks
1. **Local NL Parsing Modal:**
   - `EnhancedPersianParser` already implemented (pure Kotlin)
   - Modal UI: input → parse preview → confirm → create tasks via `TaskService`
   - Works with AI mode = NONE

2. **Daily Briefing:**
   - `BriefingService` composes: today's schedule, deadlines, habit status, Chelleh progress
   - Local mode: template-based; Remote mode: AI-summarized
   - Delivered via notification + Today screen card

3. **WebRemote Security (BUG-018):**
   - Bind to `127.0.0.1` only (verify in `WebServer.kt`)
   - Token in `EncryptedSharedPreferences` ("hamdars_webremote")
   - Fail-closed: unreadable token → 503 on all `/api/*`
   - `adb reverse` workflow documented

4. **AI Model Lifecycle (BUG-015/025):**
   - `AiRepository.verifyLocalModel()` at startup
   - `fileExists` column in `ai_local_model` (migration)
   - MISSING status + re-seeding UI
   - `AI_SEED_MODEL` broadcast handler

5. **Release Build Verification:**
   - `:app:assembleRelease --offline` (R8)
   - 16KB alignment: `unzip -v app-release.apk | grep '\.so'` → all offsets %16384 == 0
   - Install on device, 0 FATAL, debug receivers inert

### Acceptance
- Local NL parser works offline, creates tasks correctly
- Daily briefing renders in Today screen and notification
- WebRemote: localhost-only verified via `netstat`, token auth works, fail-closed tested
- AI model: file deletion → MISSING state → re-seeding works
- Release APK installs, 0 FATAL, 16KB aligned, ProGuard/R8 clean

---

## Cross-Slice Conventions

### Backstack Contract
- Tab reselection → `popUpTo(graph.startDestinationId) { saveState = true }`
- `launchSingleTop = true`, `restoreState = true`
- Scroll state preserved via `rememberSaveable` in lazy lists

### RTL Verification (Every Slice)
Each screen's commit must **name the RTL-prone elements checked**:
- Alignment (start/end vs left/right)
- Swipe/gesture direction
- Progress fill direction (Canvas explicit)
- Reading order of list/nav items
- Icon mirroring (`AutoMirrored`)

### Font Scale 130% (Every Slice)
- Sweep via `tooling/fontscale_sweep.py`
- Report CANDIDATES, not false PASS
- Fix in first round, not polish pass

### Build Verification (Every Slice)
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --offline
python3 tooling/audit_strings.py
./gradlew :app:assembleRelease --offline
adb install -r app/build/outputs/apk/release/app-release.apk
adb logcat -d --pid=$(adb shell pidof -s com.hamdars.app) | grep -E "FATAL|AndroidRuntime"  # must be 0
```

### Commit Discipline
- One commit per logical step
- Update `docs/TODO.md` checkboxes as you go
- Screenshots to `test-evidence/`
- Conventional commit messages

---

## Dependencies Between Slices

```
Slice 1 (Design System)
    ↓
Slice 2 (Nav Shell + Today Hub)  ← uses HamTheme, HamButton, etc.
    ↓
Slice 3 (Unified Data + Tasks)   ← uses Nav, Today Hub routes
    ↓
Slice 4 (Work Domain)            ← uses TaskRepository, Nav
    ↓
Slice 5 (Study/Personal)         ← uses TaskRepository, ChellehService
    ↓
Slice 6 (AI + Polish)            ← uses all repos, WebRemote, design kit
```

**No slice may skip ahead.** Each slice's `assembleDebug` must succeed before starting the next.

---

## Gate Criteria for Phase 6 Complete

1. All 6 slices implemented, built, tested
2. `verify.sh` exits 0
3. Release APK: 16KB aligned, 0 FATAL, installs on device
4. All RTL walks documented, font scale 130% swept
5. `DECISIONS.md`, `FEEDBACK_LOG.md`, `AI_HANDOFF.md` updated
6. Final commit: `feat: complete phase 6 implementation — unified life OS`