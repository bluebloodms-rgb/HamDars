# HamDars — Technical Architecture (Phase 5)

**Phase:** 5 Technical Gate
**Status:** Draft for implementation handoff

---

## 1. Package Architecture

```
com.hamdars.app
├── core                      # Cross-cutting systems (leaf — no feature deps)
│   ├── time                  # AppClock (only source of now())
│   ├── model                 # Enums, domain contracts
│   ├── format                # PersianDigits, JalaliDate, Motion
│   ├── plan                  # AutoPlanner, PlanChunk
│   ├── pomodoro              # PomodoroController, StudyLogGate
│   ├── srs                   # SM-2 scheduler, VocabCsv
│   ├── chelleh               # ChellehEngine (pure, no Android)
│   └── report                # WeeklyReportBuilder
├── data                      # Data layer (Room, Repositories, Services)
│   ├── db                    # Room entities, DAOs, Migrations
│   ├── repo                  # Repository interfaces + impls
│   └── onboarding            # OnboardingStore
├── service                   # Service layer (mutation invariants)
│   ├── TaskService
│   ├── PlanService
│   ├── ChellehService
│   ├── HabitService
│   ├── PomodoroService
│   ├── BackupService
│   └── AiAssistant
├── ai                        # AI subsystem
│   ├── provider              # AiMode, RemoteAiProvider
│   ├── settings              # ApiKeyStore, ProxyStore, AiSettingsRepository
│   ├── data                  # AiEntities, AiDao
│   ├── agent                 # ToolRegistry, AiActionExecutor
│   ├── http                  # CappedHttp, ModelFetcher
│   ├── proxy                 # ProxyConfig
│   └── parse                 # EnhancedPersianParser
├── webremote                 # Local HTTP server (port 51216)
│   ├── Router, WebApi, WebServer
│   └── AuthValidator, PassphraseStore
├── ui                        # Compose UI (depends on domain + data via Repository interfaces)
│   ├── kit                   # HamTheme, HamSheet, HamButton, HamCard, etc.
│   ├── screens               # Feature screens organized by domain
│   │   ├── today, timetable, tasks, calendar, more
│   │   ├── study, work, personal
│   │   ├── vocab, pomodoro, chelleh
│   │   ├── ai (chat, settings), webremote
│   └── navigation            # HamdarsNavApp, Tab routes
└── di                        # Hilt modules
    ├── AppModule
    ├── AiModule
    └── per-domain modules
```

### Domain Packages (feature-first)
- `study` — courses, sessions, exams, study-plan
- `work` — projects, milestones, meeting notes, work tasks
- `personal` — habits, fixed blocks, private notes, daily bites

### Shared Systems (cross-domain)
- `task` — unified Task entity with `domain` routing
- `note` — encrypted private notes
- `calendar` — unified calendar view
- `habit` — simple + growth (chelleh) habits
- `focus` — pomodoro, deep work
- `ai` — local NL parsing, remote chat, model lifecycle

---

## 2. Layer Boundaries & Invariants

### Repository Layer (PD-006)

**Principle:** Every DAO is wrapped by a Repository interface. No DAO is exposed above the Repository layer.

| Repository | Wraps DAOs | Key Responsibilities |
|------------|------------|---------------------|
| `TaskRepository` | TaskDao | Unified task CRUD, domain filtering, status transitions |
| `CourseRepository` | CourseDao, SessionDao | Course/session management |
| `HabitRepository` | HabitDao | Simple habits + checks |
| `PlanRepository` | PlanDao | PlanChunk CRUD, regeneration |
| `ChellehRepository` | ChellehDao | Growth habits, chellehs, daily bites |
| `VocabRepository` | VocabDao | Decks, cards, review logs |
| `WorkRepository` | WorkProjectDao, MilestoneDao, MeetingNoteDao | Work domain entities |
| `NoteRepository` | NoteDao | Private notes (encrypted payload) |
| `AiRepository` | AiDao | AI settings, history, suggestions, local model |
| `SettingsRepository` | SettingsDao | Single-row app settings |

**Implementation Rules:**
- Repository interfaces in `data.repo` package (domain layer)
- Repository implementations in `data.repo.impl` (data layer)
- All public functions are `suspend` and main-safe (IO dispatcher)
- Flow-returning queries expose read streams; mutations return `Unit` or entity IDs

### Service Invariant (BUG-014 / PD-008)

**Rule:** **All mutations route through Services or Repositories.** Direct DAO access by WebRemote, AI agents, or any external caller is **forbidden**.

**Current violations (9 WebRemote call sites in `WebApi.kt`):**
- Lines 241, 265, 299: `taskService.createTask`, `taskService.updateTask`, `taskService.deleteTask` ✓ (already via service)
- Lines 373, 385, 402: `courseDao.insert`, `courseDao.update`, `courseDao.delete` → **must wrap in CourseService**
- Lines 430, 440, 446: `sessionDao.insert`, `sessionDao.delete` → **must wrap in CourseService**
- Lines 468, 476, 484: `habitDao.insert`, `habitDao.update`, `habitDao.delete` → **must wrap in HabitService**
- Lines 493, 496: `habitDao.insertCheck`, `habitDao.deleteCheck` → **must wrap in HabitService**
- Lines 520, 529: `chellehService.checkIn`, `chellehService.uncheck` ✓ (already via service)
- Lines 565-569: `PomodoroService.start/pause/resume/skip/reset` ✓ (already via service)
- Lines 654: `planService.generateWeekly/daily` ✓ (already via service)

**Required refactor:** Introduce `CourseService`, `SessionService` (or extend `CourseService`), `HabitService` with the same pattern as `TaskService`.

### UI State Contract

- ViewModels emit **immutable `UiState` sealed classes**
- Single-time events via `SharedFlow` / `Channel` (no `LiveData` events)
- Explicit states: `Loading`, `Empty`, `Error(message)`, `Success(data)`
- State holders are JVM-testable (no Android deps in logic)

```kotlin
sealed interface UiState<out T> {
    data class Loading<T>(val previous: T?) : UiState<T>
    data class Success<T>(val data: T) : UiState<T>
    data class Error<T>(val message: String, val retry: (() -> Unit)?) : UiState<T>
    object Empty : UiState<Nothing>
}
```

### Security & WebRemote (PD-005 / BUG-018)

- **Server socket** bound to `127.0.0.1` only (never `0.0.0.0`)
- **All `/api/*` endpoints** require `Authorization: Bearer <token>` header
- **Token storage:** `EncryptedSharedPreferences` with file name `"hamdars_webremote"`
- **Encryption scheme:** `AES256_SIV` (key) + `AES256_GCM` (value) — same as `ApiKeyStore`
- **Unauthenticated LAN wildcard endpoints** rejected at startup
- **Passphrase login** (`/api/login`) is the only public `/api` route
- **Fail-closed:** If token cannot be read, WebRemote refuses to start / returns 503

---

## 3. Dependency Rules

```
ui          → domain + data (via Repository interfaces)
domain      → (ZERO deps on data or ui)
data        → domain + Room
core        → (leaf — no deps on features)
```

**Enforcement:**
- `domain` module has no `androidx.room` or `com.hamdars.app.data.db` imports
- `data` module implements Repository interfaces from `domain`
- `ui` module depends on Repository interfaces (Hilt-injected), never on DAOs or Services directly
- `core` has zero dependencies on any feature package

---

## 4. Cross-Cutting Concerns

### Time
- **`AppClock` is the only source of `now()`** — enforced by grep check before every commit
- Sole exception: `PomodoroController` uses `SystemClock.elapsedRealtime()` for monotonic math

### Validation
- Validation lives in **Services**, never in ViewModels or WebRemote layer
- `TaskService.validateDraft()` is the single validation point for task creation

### Backup & Restore
- `BackupService` exports/imports entire DB as JSON (single transaction, replace-all)
- `BACKUP_VERSION = 6` (v7 will be 7 with migration)
- AI keys, WebRemote token, Proxy config **never in backup** (encrypted prefs only)

### Debug Guards
- `StudyLogGate` — DEBUG build refuses background pomodoro writes
- `BuildConfig.DEBUG` gates for design gallery, debug receivers
- `STUDYLOG_COUNT` broadcast for one-command write verification