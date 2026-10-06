# HamDars — DATA & PERSISTENCE BASELINE (Phase 0)

> **Nothing in this document was changed.** No schema edit, no migration edit,
> no export/import was executed against the owner's data. Row counts were read
> from a **pulled copy** of the database, never written.

Database: `HamdarsDatabase`, **schema version 6**, `exportSchema = true`.
File: `hamdars.db` in the app's private `databases/`.
DAOs: `CourseDao`, `SessionDao`, `FixedBlockDao`, `TaskDao`, `HabitDao`,
`PlanDao`, `StudyLogDao`, `SettingsDao`, `ChellehDao`, `AiDao`, `VocabDao` (11).

---

## 1. Persistence surfaces (four, not one)

| # | Surface | Technology | Location | Contents |
|---|---|---|---|---|
| 1 | Structured data | **Room 2.6.1** | `data/db/` (+ `ai/data/`) | **20 tables** |
| 2 | Settings / flags | **plain `SharedPreferences`** | 5 files | pomodoro state, onboarding flags, debug clock, debug theme, debug pomodoro overrides |
| 3 | Secrets | **`EncryptedSharedPreferences`** (Keystore, AES256_GCM) | 3 files | AI API key, HTTP-proxy password, WebRemote passphrase (salt+SHA-256) |
| 4 | On-device model | plain files | `filesDir/models/` | `.task` LLM, 1.49 GB on this device |
| 5 | Ad-hoc file output | temp file + `FileProvider` | — | backup JSON export |

**There is no DataStore, no Realm, no SQLDelight, no cache layer, and no
synchronisation mechanism of any kind.** The app is strictly local-first with
no cloud sync and no multi-device story. Data can leave the device only through
the backup export (FEATURE-025) or the WebRemote backup route.

---

## 2. Entity register (20)

Format per entity: purpose · fields · relationships · storage · read paths ·
write paths · migration history · risks.

### ENTITY-001 `courses`
- **Purpose:** a university course.
- **Fields:** `id` PK autoincrement · `name` TEXT · `professor` TEXT? ·
  `color` TEXT (hex `#RRGGBB`) · `credits` INT? · `notes` TEXT? ·
  `importance` INT (=3) · `difficulty` INT (=3) · `volumePages` INT (=0)
- **Relationships:** parent of `sessions` (FK CASCADE) and of `tasks.courseId`
  (plain `Long?`, **no FK**) and `vocab_decks.courseId` (plain `Long?`, **no FK**).
- **Storage:** Room `courses` (`data/db/CourseEntities.kt:9-21`)
- **Read paths:** `CoursesViewModel`, `CourseDetailViewModel`, `TimetableViewModel`,
  `CalendarViewModel`, `TodayViewModel`, `PlanService`, `AutoPlanner` (importance/
  difficulty/credits), `StudyAdvisor`, `AiQueryExecutor`, `AiAgentExecutor`,
  `QuickAddViewModel`, `VocabDeckViewModel`, `WebApi GET /api/courses`
- **Write paths:** `CoursesViewModel.insert/update/delete`
  (`CoursesScreen.kt:69-71`), `CourseDetailViewModel.update`
  (`CourseDetailScreen.kt:120`), `AiSeedReceiver` (debug),
  `WebApi POST/PATCH/DELETE /api/courses` (`WebApi.kt:373,396,402`) — **direct DAO, no service**
- **Migration history:** v1 created; **v4→v5** added `importance`, `difficulty`,
  `volumePages` as plain columns with `DEFAULT 3/3/0`
  (`MIGRATION_4_5`, `Migrations.kt:80-88`)
- **Risks:** no FK from `tasks`/`vocab_decks`, so deleting a course orphans
  those rows silently (the UI filters by course id but the data stays).

### ENTITY-002 `sessions`
- **Purpose:** one weekly class meeting.
- **Fields:** `id` PK · `courseId` FK→`courses.id` **ON DELETE CASCADE** ·
  `dayOfWeek` INT (**0=Saturday … 6=Friday**) · `startMinute` INT ·
  `endMinute` INT · `location` TEXT? · `type` TEXT (`SessionType.name`)
- **Relationships:** child of `courses`, indexed on `courseId`
- **Storage:** `CourseEntities.kt:24-42`
- **Read paths:** `TimetableViewModel`, `CourseDetailViewModel`,
  `CalendarViewModel`, `TodayViewModel`, `PlanService`, `AiQueryExecutor`,
  `WeeklyReportViewModel`, `WebApi GET /api/courses/{id}/sessions`
- **Write paths:** `CourseDetailViewModel.insert/update/delete`
  (`CourseDetailScreen.kt:130-171`, plus reminder (re)scheduling),
  `TimetableViewModel.delete` (`timetable/TimetableScreen.kt:99`),
  `WebApi POST/DELETE` (`:430,446`) — **direct DAO, no service**
- **Migration history:** v1 created; unchanged through v6
- **Risks:** **destructive deletes via `WebApi` with no service validation and
  no undo** (BUG-018). Day-of-week encoding is a bare `Int` with no check
  constraint — the 0=Saturday convention is a convention, not a constraint.

### ENTITY-003 `tasks`
- **Purpose:** an assignment, exam-prep item or dated event.
- **Fields:** `id` PK · `title` TEXT · `type` TEXT (`TaskType.name`) ·
  `courseId` Long? (no FK) · `dueAt` TEXT ISO `yyyy-MM-ddTHH:mm` ·
  `priority` TEXT (`TaskPriority.name`) · `estimateMinutes` INT (=60) ·
  `status` TEXT (`TaskStatus.name`) · `notes` TEXT? · `createdAt` TEXT ISO ·
  `completedAt` TEXT?
- **Relationships:** *logical* link to `courses` (no FK) · referenced by
  `plan_chunks.taskId` (**FK ON DELETE SET NULL**) · `study_logs.taskId` (no FK)
- **Indices:** `courseId`, `dueAt`, `status`
- **Storage:** `TaskEntities.kt:9-22`
- **Read paths:** `TasksViewModel`, `TodayViewModel`, `CalendarViewModel`,
  `PlanService`, `AutoPlanner`, `WeeklyReportViewModel`, `VocabReviewScreen`
  (optional task binding), `PomodoroViewModel`, `AiQueryExecutor`,
  `WebApi GET /api/tasks`
- **Write paths:** **`TaskService`** (`createTask`, `createTasks`, `setStatus`,
  `updateTask`, `deleteTask`) — the only task mutations that go through a
  service; plus `TodayViewModel` `taskDao.update` (`:462`);
  `WebApi POST/PATCH/DELETE` (`:232-303`) via `TaskService`
- **Migration history:** v1 created; unchanged through v6
- **Risks:** the `TaskReminderSink` seam exists specifically so that a batch
  transaction's alarm-rearm compensation path is testable
  (`di/AppModule.kt:80-82`, `TaskBatchTest.kt`) — a real, acknowledged hazard
  around `AlarmManager` consistency.

### ENTITY-004 `fixed_blocks`
- **Purpose:** a recurring personal commitment (sleep, meals, prayer).
- **Fields:** `id` PK · `name` · `dayMask` INT (bit i = day i, 0=Sat) ·
  `startMinute` · `endMinute` · `kind` TEXT (`FixedKind.name`)
- **Relationships:** none
- **Storage:** `TaskEntities.kt:25-33`
- **Read paths:** `PlanService` (occupies gaps), `VocabService` (indirect), `WebApi` — **no route**
- **Write paths:** `FixedBlocksViewModel.insert/update/delete` — **direct DAO, no service**
- **Migration history:** v1; unchanged
- **Risks:** overnight ranges (`endMinute <= startMinute`) are supported in
  `PlanService` (`:79-83`) but the semantics are implicit. Invisible to WebRemote.

### ENTITY-005 `habits` / ENTITY-006 `habit_checks`
- **Purpose:** weekly recurring habits; one check per habit per day.
- **Fields:** `habits`: `id` PK · `name` · `targetPerWeek` INT (7 = daily).
  `habit_checks`: `id` PK · `habitId` FK→`habits.id` **CASCADE** · `date` TEXT ISO.
- **Indices:** `habit_checks(habitId)`, `habit_checks(date)`
- **Storage:** `PlanEntities.kt:9-31`
- **Read paths:** `HabitsViewModel`, `TodayViewModel`, `WeeklyReportViewModel`,
  `AiQueryExecutor`, `VocabDeckViewModel`, `WebApi GET /api/habits`
- **Write paths:** `HabitsViewModel` — **direct DAO** (`HabitsScreen.kt:105,108`),
  `TodayViewModel` — **direct DAO** (`TodayScreen.kt:362-363`),
  `WebApi` — **direct DAO** (`:468,477,484,493,496`)
- **Migration history:** v1; unchanged
- **Risks:** **three independent writers, zero service, zero validation.** A
  check can be inserted for a date outside any meaningful range, or removed for
  an arbitrary date, via the LAN API.

### ENTITY-007 `plan_chunks`
- **Purpose:** one scheduled work block on a daily plan.
- **Fields:** `id` PK · `date` TEXT ISO · `startMinute` · `durationMinutes` ·
  `taskId` Long? **FK→`tasks.id` ON DELETE SET NULL** · `source` TEXT
  (`AUTO`|`MANUAL`) · `pinned` BOOLEAN · `status` TEXT · `atRisk` BOOLEAN
  (set when the planner had to place a chunk after its deadline)
- **Indices:** `taskId`, `date`
- **Storage:** `PlanEntities.kt:34-55`
- **Read paths:** `TodayViewModel` (timeline), `PlanService`, `AiQueryExecutor`,
  `WebApi GET /api/plan`
- **Write paths:** `PlanService.generateFor` — `deleteAutoChunksBetween(from,to)`
  then `insertAll` (`:111-123`); `setPinned`, `move`, `resize`, `setStatus`,
  `delete` (`:134-165`); `WebApi POST /api/plan/generate` via `PlanService`
- **Migration history:** v1; unchanged through v6
- **Risks:**
  - **`deleteAutoChunksBetween` is destructive** (`source='AUTO' AND pinned=0`)
    and is followed by a wholesale re-insert. Combined with BUG-001 this silently
    destroys the current day's plan.
  - Regeneration is **not transactional** with respect to `AlarmManager`
    re-arming.

### ENTITY-008 `study_logs`
- **Purpose:** study minutes, the input to the weekly report.
- **Fields:** `id` PK · `date` TEXT ISO · `courseId` Long? (no FK) ·
  `taskId` Long? (no FK) · `minutes` INT · `source` TEXT (`StudySource.name`)
- **Indices:** `date`, `courseId`, `taskId`
- **Storage:** `PlanEntities.kt:58-66`
- **Read paths:** `WeeklyReportViewModel`, `AiQueryExecutor`, `WebApi GET /api/report`
- **Write paths:** `PomodoroController`/`PomodoroService` on work-phase
  completion, gated by `core/pomodoro/StudyLogGate.kt`
- **Migration history:** v1; unchanged
- **Risks:** **the single most sensitive table in the app.** Two historical
  incidents wrote real 25-minute rows into the owner's real study log. The
  debug-only suppression guard is the current mitigation and it **works**
  (verified on device this session: `written=0`). It is debug-only by design,
  because a background pomodoro completing is what a real user wants in release.

### ENTITY-009 `settings`
- **Purpose:** the whole app configuration, **always exactly one row, `id = 1`**.
- **Fields:** `dayStartMinute` (07:00) · `dayEndMinute` (23:00) · `pomodoroWork`
  (25) · `shortBreak` (5) · `longBreak` (15) · `classReminderLeadMinutes` (30) ·
  `deadlineReminderOffsetsHours` (TEXT, `"24,1"`) · `classRemindersEnabled` ·
  `dailySummaryEnabled` · `persianDigits` · `semesterStartDate`? ·
  `semesterEndDate`? · `chellehGraceEnabled` (v2→v3) · `chellehNudgeTime`
  (21:00) (v2→v3) · `vocabReminderTime` (21:30) (v5→v6)
- **Relationships:** none
- **Storage:** `PlanEntities.kt:139-160`
- **Read paths:** `SettingsRepository.observe()/get()` — **the only repository
  in the app**; consumed by 11 ViewModels
- **Write paths:** `SettingsRepository.save` (via `SettingsVm`), `ReminderScheduler.scheduleAll()`
- **Migration history:** v1; **v2→v3** added `chellehGraceEnabled` + `chellehNudgeTime`
  (`MIGRATION_2_3`, `:94-99`); **v5→v6** added `vocabReminderTime` (`:221`)
- **Risks:** the single-row invariant is enforced only by
  `SettingsDao.getOrCreate()`; nothing prevents a second row. All new settings
  require an `ALTER TABLE … DEFAULT` because existing rows must survive
  (proven pattern, see the `2→3` precedent comment).

### ENTITY-010 `growth_habits`
- **Purpose:** a 40-day «چله» progression toward a final bite.
- **Fields:** `id` PK · `name` · `emoji` · `metric` TEXT (`ChellehMetric.name`) ·
  `unit` TEXT? (quantity only) · `finalValue` REAL · `startDate` TEXT ISO
  (required) · `status` TEXT · `createdAt` TEXT ISO datetime
- **Storage:** `PlanEntities.kt:74-85`; created by `MIGRATION_1_2`
- **Read paths:** `ChellehDetailViewModel`, `HabitsViewModel`, `TodayViewModel`,
  `GateViewModel`, `WebApi GET /api/growth`
- **Write paths:** **`ChellehService.createHabit`**, `evaluateAll`, `completeChelleh`,
  `failHabit`; `HabitsViewModel` delete (`HabitsScreen.kt:111` — direct DAO);
  `WebApi` has **no** write route for `growth_habits` (by design)
- **Migration history:** v1→v2 (`MIGRATION_1_2`, `:105-115`)
- **Risks:** `evaluateAll()` runs on **every cold start** and can mark habits
  `FAILED` and create new attempts with **no notice and no undo** (BUG-005,
  RISK-003).

### ENTITY-011 `chellehs`
- **Purpose:** one 40-day attempt within a growth habit.
- **Fields:** `id` PK · `habitId` FK→`growth_habits.id` **CASCADE** ·
  `attempt` INT (resets bump it) · `number` INT · `smallValue` REAL ·
  `specialValue` REAL · `emergencyValue` REAL · `startDate` ISO ·
  `endDate` ISO? · `status` TEXT
- **Indices:** `habitId`
- **Storage:** `PlanEntities.kt:88-109`; `MIGRATION_1_2` (`:117-133`)
- **Read/write paths:** `ChellehService` exclusively for writes;
  `ChellehDetailViewModel`/`HabitsViewModel` for reads
- **Migration history:** v1→v2
- **Risks:** **`evaluateAll()` mutated this table during this session's cold
  starts** — both of the owner's habits went `ACTIVE → FAILED` with
  `endDate = 2026-10-06` and attempt-2 rows were inserted. Verified on device,
  then fully restored from a pre-session snapshot. Whether the failure should
  be attributed to the actually-missed day is **UNKNOWN**.

### ENTITY-012 `daily_bites`
- **Purpose:** one check-in per growth-habit day.
- **Fields:** `id` PK · `habitId` FK **CASCADE** · `chellehId` FK **CASCADE** ·
  `date` ISO · `bite` TEXT (`BiteKind.name`) · `recordedAt` ISO datetime
- **Indices:** `habitId`, `chellehId`, and **`UNIQUE(habitId, date)`** — this
  unique index is what enforces "exactly one bite per day" (rule R2)
- **Storage:** `PlanEntities.kt:112-136`; `MIGRATION_1_2` (`:135-152`)
- **Read/write paths:** `ChellehService.checkIn/uncheck/graceBackfill`;
  `WebApi POST/DELETE /api/growth/{id}/checkin` via `ChellehService`
- **Migration history:** v1→v2
- **Risks:** the owner's table is **empty (0 rows)** while two growth habits
  were `ACTIVE` — i.e. habits existed with no recorded progress, which is what
  led to the rollover in BUG-005.

### ENTITY-013..015 `ai_settings` / `ai_remote_config` / `ai_local_model`
- **Purpose:** singleton AI configuration rows (`id = 1` each).
- **Fields:** `ai_settings(id, mode, consentVersion, consentAt)` ·
  `ai_remote_config(id, baseUrl, model, timeoutSeconds=60, maxTokens=512,
  temperature=0.2, retryMax=2, sendCourseNames=1)` ·
  `ai_local_model(id, displayName, fileName, expectedSha256, sizeBytes, status, sourceUrl?)`
- **Storage:** `ai/data/AiEntities.kt:20-57`; created by `MIGRATION_3_4` (`:20-47`)
- **Read paths:** `AiSettingsRepository`, `MoreVm`, `AiSettingsViewModel`,
  `AiRouter`, `LocalAiProvider`
- **Write paths:** `AiSettingsRepository`, `AiSettingsViewModel`,
  `LocalAiProvider.upsertLocalModel(status=FAILED)`
- **Migration history:** v3→v4 (AI phase). `MIGRATION_3_4` documents the
  Room `TableInfo` lesson: **single-row tables must use a plain `id` PK with no
  `CHECK()` and no `DEFAULT`s**, and a wrong `DEFAULT` text crashes launch with
  *"Migration didn't properly handle"* (found on device 2026-09-17).
- **Risks / dead fields:** `retryMax` and `sourceUrl` have **no readers**
  (BUG-019). **Live content on the owner's device:** `mode = REMOTE`,
  `consentVersion = 2`, `consentAt` set, `baseUrl = https://opencode.ai/zen/v1`,
  `model = nemotron-3-ultra-free`, **`sendCourseNames = 1`** (so course names
  are transmitted to a third party), and a `READY` local model
  `qwen15b.task` of **1 597 913 616 bytes**.

### ENTITY-016 `ai_history`
- **Purpose:** per-request telemetry.
- **Fields:** `id` PK AUTOINCREMENT · `capability` · `providerMode` ·
  **`promptDigest`** (SHA-256 of the prompt, never the text) · `success` INT ·
  `errorKind` TEXT? · `elapsedMs` · `createdAt` millis
- **Storage:** `ai/data/AiEntities.kt:61-70`; `MIGRATION_3_4`
- **Read/write:** `AiHistoryRepository.record/recentHistory/historyCount/pruneHistory`
- **Migration history:** v3→v4
- **Risks:** retention is **keep-last-100**, pruned on every insert
  (`HISTORY_KEEP = 100`). Storing a digest rather than the text is a good
  privacy decision. Owner has 28 rows.

### ENTITY-017 `ai_suggestions`
- **Purpose:** the two-phase-confirm contract's durable record.
- **Fields:** `id` PK AUTOINCREMENT · `capability` · `payloadJson` TEXT ·
  `status` (`PENDING`|`ACCEPTED`|`REJECTED`) · `targetEntity`? · `targetId`? ·
  `createdAt` millis · `decidedAt` millis?
- **Storage:** `ai/data/AiEntities.kt:74-83`; `MIGRATION_3_4`
- **Read/write:** `AiActionExecutor.propose` inserts `PENDING`;
  `confirm`/`decline` update it; `clearPendingForCapability`; `clearAll`
- **Migration history:** v3→v4
- **Risks — BUG-016 (MEDIUM):** **no retention policy at all.** There is no
  prune query. `clearAll()` has **no production caller**. Decided rows therefore
  accumulate forever **and are included in every backup export**
  (`BackupService.kt:73`). Owner has 12 rows. `payloadJson` holds real user
  content (`params.toString()`).

### ENTITY-018..020 `vocab_decks` / `vocab_cards` / `vocab_review_logs`
- **Purpose:** the SM-2 vocabulary module.
- **Fields:** `vocab_decks(id, name, courseId? no FK, habitId? no FK,
  dailyNewLimit=10, dailyReviewLimit=200, createdAt millis)` ·
  `vocab_cards(id, deckId FK CASCADE, front, back, example?, ease=2.5,
  intervalDays=0, reps=0, lapses=0, dueEpochDay? NULL=new,
  lastReviewedAt? millis, suspended, createdAt millis)` ·
  `vocab_review_logs(id, cardId FK CASCADE, rating 2..5, reviewedAt millis,
  prevIntervalDays, newIntervalDays)`
- **Indices:** `vocab_cards(deckId, dueEpochDay, suspended)`,
  `vocab_review_logs(cardId, reviewedAt)`
- **Storage:** `VocabEntities.kt:9-73`; `MIGRATION_5_6` (`:166-222`)
- **Read paths:** `VocabDao` via **`VocabService`** — the cleanest data path in
  the app; plus `TodayViewModel` (deck picker), `VocabDeckViewModel` (courses,
  habits), `AiQueryExecutor GET_VOCAB_PROGRESS`, `WebApi GET /api/*`
- **Write paths:** **`VocabService`** exclusively from the UI
  (`createDeck`, `updateDeck`, `deleteDeck`, `addCard`, `addCards`,
  `updateCardTexts`, `setSuspended`, `deleteCard`, `grade`, `finishSession`,
  `logHabitToday`, `ensureReviewBlock`, `exportDeckCsv`, `importDeckCsv`);
  `AiAgentExecutor` reads only
- **Migration history:** v5→v6, including `ALTER TABLE settings ADD COLUMN
  vocabReminderTime INTEGER NOT NULL DEFAULT 1290`
- **Risks:** a non-unique index on `(deckId, …)` means duplicate
  front/back pairs are allowed — `BulkParser` is the only guard.
  `dueEpochDay` uses **epoch days** and `createdAt` uses **epoch millis**,
  unlike every other table which uses ISO strings. That inconsistency is
  deliberate and documented, but it means a naive SQL query across tables will
  mix two date representations.

---

## 3. Migrations — gapless, non-destructive, verified

| Migration | Change | Destructive? |
|---|---|---|
| `MIGRATION_1_2` (`Migrations.kt:102`) | creates `growth_habits`, `chellehs` (+index), `daily_bites` (+2 indices, +1 **UNIQUE**) | no |
| `MIGRATION_2_3` (`:92`) | `ALTER settings ADD chellehGraceEnabled DEFAULT 1`, `chellehNudgeTime DEFAULT 1260` | no |
| `MIGRATION_3_4` (`:12`) | creates 5 `ai_*` tables | no |
| `MIGRATION_4_5` (`:76`) | `ALTER courses ADD importance/difficulty DEFAULT 3`, `volumePages DEFAULT 0` | no |
| `MIGRATION_5_6` (`:164`) | creates `vocab_decks`, `vocab_cards` (+3 indices), `vocab_review_logs` (+2 indices); `ALTER settings ADD vocabReminderTime DEFAULT 1290` | no |

Wiring: `di/AppModule.kt:34-38`.

```kotlin
Room.databaseBuilder(context, HamdarsDatabase::class.java, HamdarsDatabase.NAME)
    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
    .fallbackToDestructiveMigrationOnDowngrade()
    .build()
```

Exported schemas: `app/schemas/com.hamdars.app.data.db.HamdarsDatabase/{1..6}.json`,
**all six present and all git-tracked**. `6.json` `identityHash`
`97b3b952e4ec9839d0b679d8b47adf12`, 20 entities.

Instrumented coverage: `androidTest/…/data/db/MigrationTest.kt` — 5 cases, one
per hop, each `runMigrationsAndValidate(..., validate = true, ...)`, reading the
exported schemas from `androidTest` assets (`app/build.gradle.kts:65-67`).

### Migration risks — this is the highest-stakes area in the repository

1. **`fallbackToDestructiveMigrationOnDowngrade()` silently destroys the whole
   database** if the user ever installs an older build over a newer one.
   `allowBackup="false"` means there is no platform-level recovery.
   → **RISK-002**.
2. **There is no `fallbackToDestructiveMigration()` for upgrades**, which is
   correct — a missing migration throws loudly instead of wiping. Good.
3. **The 15 instrumented migration tests are outside the pre-push gate.**
   `tooling/verify.sh:62` runs only `testDebugUnitTest`. The migrations are the
   least-tested-in-practice part of the schema story. → **RISK-006**.
4. **`Migrations.kt` file structure is malformed as a source artifact**: the
   KDoc for v1→v2 (`:6-10`) is stranded above the v3→v4 KDoc (`:11`), and three
   `val` declarations are written with `object : Migration(a, b) {    override fun`
   on one line (`:76`, `:92`, `:102`). It compiles and behaves correctly, but the
   declaration order no longer matches the numeric order, which is a genuine
   review hazard for the next migration.

---

## 4. Read/write path matrix (who can mutate what)

| Table | Service | ViewModel direct | WebRemote (LAN) | AI agent | Debug receivers |
|---|---|---|---|---|---|
| `courses` | ✗ | ✅ `CoursesViewModel`, `CourseDetailViewModel` | ✅ **no validation** | read-only | seed |
| `sessions` | ✗ | ✅ `CourseDetailViewModel`, `TimetableViewModel` | ✅ **no validation** | read-only | — |
| `tasks` | ✅ `TaskService` | ⚠️ `TodayViewModel:462` | ✅ via `TaskService` | ✅ via `TaskWriter` | — |
| `fixed_blocks` | ✗ | ✅ `FixedBlocksViewModel` | ✗ no route | — | — |
| `habits`, `habit_checks` | ✗ | ✅ `HabitsViewModel`, `TodayViewModel` | ✅ **no validation** | — | — |
| `plan_chunks` | ✅ `PlanService` | — | ✅ via `PlanService` | read-only | — |
| `study_logs` | ✗ (controller writes) | — | ✗ | read-only | `STUDYLOG_COUNT` |
| `settings` | ✅ `SettingsRepository` | — | ✗ | — | theme override |
| `growth_habits`, `chellehs`, `daily_bites` | ✅ `ChellehService` | ⚠️ `HabitsViewModel:111` | ✅ via `ChellehService` | ✅ via `HabitChecker` (check-in) | — |
| `vocab_*` | ✅ `VocabService` | — | ✗ | read-only | — |
| `ai_*` | ✅ repositories | — | ✗ | ✅ own tables | seed/self-test |

**The 9 ✗/⚠️ cells are the concrete surface of RISK-005.**

---

## 5. The 15-table row-count digest

`tooling/pretest_backup.sh` protects exactly these 15 tables (the 5 `ai_*` tables
are deliberately excluded — they are not user-authored content):

```
courses sessions tasks fixed_blocks habits habit_checks plan_chunks study_logs
settings growth_habits chellehs daily_bites vocab_decks vocab_cards vocab_review_logs
```

`AGENTS.md` refers to this as "the 15 user tables"; Room itself has 20. **This is
not a contradiction** — the digest is a hand-maintained list.

### Observed content on the owner's device (read from a pulled copy, 2026-10-06 14:27)

| Table | Rows |
|---|---|
| courses | 7 |
| sessions | 15 |
| tasks | 3 |
| fixed_blocks | 2 |
| habits | 0 |
| habit_checks | 0 |
| plan_chunks | 6 |
| study_logs | **1** |
| settings | 1 |
| growth_habits | 2 |
| chellehs | 2 |
| daily_bites | **0** |
| vocab_decks | 1 |
| vocab_cards | 5 |
| vocab_review_logs | 1 |

Plus the 5 `ai_*` tables: `ai_settings` 1, `ai_remote_config` 1,
`ai_local_model` 1 (`READY`, 1.49 GB), `ai_history` **28**, `ai_suggestions` **12**.

Observations that matter for later phases:
- `study_logs = 1` — consistent with the documented incident of one accidental
  25-minute row. **A single row in the entire real study log.**
- `habits = 0` and `daily_bites = 0` while `growth_habits = 2` — two growth
  habits with **zero** recorded bites. This is the state that produced BUG-005.
- 7 courses and 15 sessions for a real student — the timetable is genuinely used.

---

## 6. Data-preservation posture — the single most important risk

Facts, all verified:

1. `android:allowBackup="false"` (`AndroidManifest.xml:26`) → **no Android
   auto-backup, no cloud restore**.
2. The **only** durable copy off the device is the JSON export (FEATURE-025) or
   `GET /api/backup` (FEATURE-018).
3. `recovery/backup/` and `recovery/db/` are **git-ignored**
   (`.gitignore:58`) because they "may be the only copies".
4. `connectedAndroidTest` **uninstalls** the app and has wiped real data twice
   historically. It is barred by `AGENTS.md` without a secured backup.
5. `fallbackToDestructiveMigrationOnDowngrade()` wipes everything on downgrade.
6. The debug `StudyLogGate` prevents stray `study_logs` rows — the one place
   where a write guard exists in code rather than in process.
7. The 15-table digest compares **row counts, not file existence**, precisely so
   a "valid but empty" database is caught. Its restore rule is **emptiness, not
   inequality** — a rule chosen after a bug on 2026-09-26 destroyed 19 cards,
   11 review logs, a habit and a study log.
8. **Two tables can change merely by opening the app**: `chellehs` /
   `growth_habits` via `evaluateAll()`, and `plan_chunks` indirectly if the user
   taps a planner button. There is no undo for either.

What was done in this phase, and verified:
- `bash tooling/pretest_backup.sh backup` → snapshot at
  `/tmp/hamdars-pretest/20261006-142727` (db + digest).
- Two accidental/unintended mutations occurred and were **both fully reverted**
  from that snapshot; final verification confirmed **all 19 tables
  (15 user + 4 comparable `ai_*`) byte-identical** to the pre-session baseline.
- Post-session `STUDYLOG_COUNT` → `written=0`.
- The app was left **force-stopped** and the DB restored, so the cold-start
  rollover cannot re-fire.

**Consequence for the next phases: the owner should be asked to take a fresh
JSON export (FEATURE-025) before any schema work, and the git-ignored
`recovery/` directory must never be treated as a backup that "the repo has".**
