# HamDars — Full Rebuild Specification

> Purpose: everything a competent AI with **zero prior context** needs to
> reimplement the HamDars Android app from scratch and reach parity.
> Persian UI strings are quoted **verbatim** — reproduce them exactly
> (mind ZWNJ `U+200C`, Persian digits, Arabic-letter bans in §4.6).
> All paths are relative to the repo root unless marked absolute.

## 0. How to build (read in this order)

1. §1 product map — what the app is.
2. §2 foundation — toolchain, manifest, Room, DI, clock, channels. Get this
   compiling first (no UI needed).
3. §3 domain — pure Kotlin engines + services. Every rule is specified;
   write the unit tests from §7 alongside.
4. §4 UI — navigation graph, screens, theme, onboarding, conventions.
5. §5 AI — the assistant ladder, providers, stores, debug receivers.
6. §6 WebRemote — embedded server + browser SPA.
7. §7 verification — commands, adb recipes, test inventory, done-criteria.
8. §8 gotcha ledger — bugs already found and fixed; do not reintroduce.

Build order that works: foundation → domain+tests → UI → AI → WebRemote,
verifying with §7 after each stage.

## 1. Product map

HamDars («هم‌درس», "classmate") is an **offline-first, Persian (RTL),
single-user study planner** for Iranian university students. No accounts,
no servers, no analytics. Package `com.hamdars.app`, version `1.0 (1)`.

Feature modules:

| # | Module | What it does | Key files |
|---|---|---|---|
| M1 | Courses & timetable | Courses, weekly class sessions, week-grid view | `data/db/Course*`, `ui/screens/courses/*`, `ui/screens/timetable/*` |
| M2 | Tasks & deadlines | Tasks with types/priorities/estimates, deadline alarms | `data/db/Task*`, `service/TaskService.kt`, `ui/screens/TasksScreen.kt` |
| M3 | Auto-planner | Generates daily/weekly study plans from gaps | `core/plan/*`, `service/PlanService.kt` |
| M4 | Habits + Chelleh | Weekly habits + 40-day «چله» growth engine | `core/chelleh/*`, `service/ChellehService.kt` |
| M5 | Pomodoro | Foreground timer, survives app kill, writes study logs | `service/Pomodoro*.kt`, `core/pomodoro/*` |
| M6 | Reminders & backup | Exact alarms, JSON export/import | `service/ReminderScheduler.kt`, `service/BackupService.kt` |
| M7 | Reports & settings | Weekly report, day windows, battery, semester | `core/report/*`, `ui/screens/more/*` |
| M8 | Onboarding | Carousel, coach tours, changelog | `ui/onboarding/*`, `data/onboarding/*` |
| M9 | AI assistant | Rule parse → on-device or remote LLM refine | `ai/*` (§5) |
| M10 | WebRemote | Control the app from a PC browser on `:51216` | `webremote/*`, `assets/webremote/*` (§6) |

Global invariants:

- **Offline-only by default.** The sole exception is opt-in remote AI
  (§5.4). Never add network code paths elsewhere.
- **Persian-first.** All user strings Persian; Jalali calendar; Saturday-first
  week (`0=Saturday..6=Friday` everywhere); Persian digits in UI.
- **No system-time calls.** Everything flows through `AppClock` (§2.5).
- **Validation lives in services**, never in ViewModels or the WebRemote
  layer — both call the same service methods.

## 2. Foundation

### 2.1 Toolchain (exact)

| Component | Version | Where |
|---|---|---|
| AGP | 8.5.2 | root `build.gradle.kts` |
| Kotlin | 1.9.22 | root `build.gradle.kts` |
| Hilt | 2.50 | root + app `build.gradle.kts` |
| KSP | 1.9.22-1.0.17 | root `build.gradle.kts` |
| Gradle wrapper | 8.7 | `gradle/wrapper/gradle-wrapper.properties` |
| JDK | 17 (bundled at `tooling/jdk-17.0.20.1+1`, `org.gradle.java.home` in `gradle.properties`) | `gradle.properties` |
| `compileSdk` / `targetSdk` | 34 | `app/build.gradle.kts` |
| `minSdk` | 26 | `app/build.gradle.kts` |
| JVM target / Java compat | 17 | `app/build.gradle.kts` |
| Compose compiler | 1.5.8 | `app/build.gradle.kts` |
| Compose BOM | 2024.02.01 | `app/build.gradle.kts` |
| Room | 2.6.1 (`runtime`, `ktx`, `compiler` via ksp, `room-testing` androidTest) | `app/build.gradle.kts` |
| tasks-genai (MediaPipe on-device LLM) | 0.10.35 | `app/build.gradle.kts` |
| kotlinx-coroutines-android | 1.7.3 | `app/build.gradle.kts` |
| Gson | 2.10.1 (backup JSON + WebRemote) | `app/build.gradle.kts` |
| security-crypto | 1.1.0-alpha06 (encrypted API-key + WebRemote passphrase stores) | `app/build.gradle.kts` |
| ABIs | **arm64-v8a only** (MediaPipe ships 4 ABIs ~108 MB; keep APK lean) | `app/build.gradle.kts` `ndk.abiFilters` |

Dependencies (`app/build.gradle.kts`): Compose BOM 2024.02.01
(`ui`, `ui-tooling-preview`, `material3`, `material-icons-extended`,
debug-only `ui-tooling`); `core-ktx 1.12.0`; lifecycle
`runtime-ktx / runtime-compose / viewmodel-compose 2.7.0`;
`activity-compose 1.8.2`; `navigation-compose 2.7.7`; Room
`runtime / ktx 2.6.1` + `room-compiler` (ksp) + `room-testing`
(androidTest); Hilt `hilt-android 2.50` + compiler (ksp) +
`hilt-navigation-compose 1.1.0`; `kotlinx-coroutines-android 1.7.3`;
**Gson 2.10.1** (backup JSON + WebRemote); `security-crypto
1.1.0-alpha06` (encrypted API-key store); **MediaPipe
`tasks-genai 0.10.35`** (first 16KB-aligned build; 0.10.20 triggered the
OS 16KB warning); JUnit 4.13.2 + `kotlinx-coroutines-test` (unit tests);
espresso 3.5.1 + `ui-test-junit4` + `test.ext:junit 1.1.5`
(androidTest). **Deliberately absent: WorkManager** — scheduling is
AlarmManager + receivers only (WorkManager would merge
`ACCESS_NETWORK_STATE` and add a startup provider).

Build config: Room schemas exported to `app/schemas` (KSP
`room.schemaLocation`); `androidTest.assets.srcDirs schemas/`;
release = debug-key signed, minified, `proguard-rules.pro` (keep
`com.hamdars.app.data.**`, `-dontwarn com.google.auto.value.**`,
strip `Log.d/v/i`); debug = unminified; `lint.checkReleaseBuilds=false`
(offline); `packaging.resources.excludes /META-INF/{AL2.0,LGPL2.1}`.
Repo mirrors: `settings.gradle.kts` uses Aliyun/Tencent mirrors because
`dl.google.com` is unreachable in the build environment, plus a KSP
plugin-marker resolution workaround — keep both if builds fail to
resolve.

### 2.2 Manifest (`app/src/main/AndroidManifest.xml`)

Permissions: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`,
`SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, `WAKE_LOCK`,
`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `INTERNET`
(INTERNET is **only** for opt-in remote AI, default mode NONE).
Application: `.HamdarsApp`, `allowBackup=false` (backup is explicit JSON
export), `usesCleartextTraffic=true` (deliberate: user-chosen
Ollama-on-LAN `http://`; UI warns on `http://` URLs), RTL on,
`Theme.HamDars`. One activity (`.MainActivity`, launcher,
`adjustResize`). Receivers: `BootReceiver` (`BOOT_COMPLETED` **only** —
see §8 B15), `ReminderReceiver` (`FIRE_DEADLINE`, `FIRE_CLASS`,
`FIRE_SUMMARY`, `FIRE_CHELLEH`, `RESCHEDULE`). Provider: FileProvider
`${applicationId}.fileprovider` (backup share). Services (both
`exported=false`, `specialUse`): `PomodoroService`, `WebRemoteService`.
Debug manifest adds 7 exported receivers: `FakeClockReceiver`
(`SET_FAKE_NOW`/`CLEAR_FAKE_NOW`), `PomodoroDebugReceiver`,
`BackupDebugReceiver` (`DEBUG_RESTORE`), `ThemeDebugReceiver`,
`OnboardingDebugReceiver`, `AiSelfTestReceiver` (`AI_SELF_TEST`),
`AiSeedReceiver` (`AI_SEED_MODEL`).

### 2.3 Room database (`data/db/HamdarsDatabase.kt`, v4, file `hamdars.db`)

Builder adds `MIGRATION_1_2/2_3/3_4` + `fallbackToDestructiveMigrationOnDowngrade`.
Dates are ISO strings (`yyyy-MM-dd`, datetimes `yyyy-MM-ddTHH:mm`);
day-of-week `0=Saturday..6=Friday`; minutes-from-midnight for times.

Tables (17): `courses(id,name,professor?,color,credits?,notes?)`;
`sessions(id,courseId,dayOfWeek,startMinute,endMinute,location?,type,
FK→courses CASCADE)`; `tasks(id,title,type,courseId?,dueAt,priority,
estimateMinutes=60,status,notes?,createdAt,completedAt?,
indices on courseId/dueAt/status)`; `fixed_blocks(id,name,dayMask
(bit i = day i),startMinute,endMinute,kind)`; `habits(id,name,
targetPerWeek)`; `habit_checks(id,habitId,date,FK CASCADE)`;
`plan_chunks(id,date,startMinute,durationMinutes,taskId? (FK SET NULL),
source,pinned=false,status,atRisk=false)`; `study_logs(id,date,courseId?,
taskId?,minutes,source)`; `settings` (single row id=1: dayStart 420,
dayEnd 1380, pomodoroWork 25, shortBreak 5, longBreak 15,
classReminderLead 30, deadlineOffsets `"24,1"`, classReminders on,
dailySummary off, persianDigits on, semester dates?, chellehGrace on,
chellehNudge 1260); `growth_habits(id,name,emoji,metric,unit?,
finalValue,startDate,status,createdAt)`; `chellehs(id,habitId,attempt,
number,small/special/emergencyValue,startDate,endDate?,status,
FK CASCADE)`; `daily_bites(id,habitId,chellehId,date,bite,recordedAt,
UNIQUE(habitId,date), FKs CASCADE)`; `ai_settings(id=1,mode=NONE,
consentVersion=0,consentAt?)`; `ai_remote_config(id=1,baseUrl,model,
timeoutSeconds=60,maxTokens=512,temperature=0.2,retryMax=2,
sendCourseNames=1)`; `ai_local_model(id=1,displayName,fileName,
expectedSha256,sizeBytes,status,sourceUrl?)`; `ai_history(id,
capability,providerMode,promptDigest(SHA only),success,errorKind?,
elapsedMs,createdAt)`; `ai_suggestions(id,capability,payloadJson,
status=PENDING,targetEntity?,targetId?,createdAt,decidedAt?)`.

`ai_history` is **pruned to the newest 100 rows after every insert**
(`AiHistoryRepository.HISTORY_KEEP` + `AiDao.pruneHistory`, locked by
`AiHistoryRetentionTest`). Rows hold a SHA-256 digest, never prompt text, and
nothing reads more than the recent window, so an unbounded log would only grow
the database and every backup — and keep a longer-lived fingerprint of the
user's study activity. See TEST_REPORT "Item 9" for the full decision.

Migrations (exact SQL): 1→2 creates `growth_habits`, `chellehs` (+index),
`daily_bites` (+2 indices + UNIQUE(habitId,date)), all `IF NOT EXISTS`,
non-destructive. 2→3 `ALTER TABLE settings ADD COLUMN
chellehGraceEnabled INTEGER NOT NULL DEFAULT 1` and `chellehNudgeTime
... DEFAULT 1260`. 3→4 creates the 5 `ai_*` tables with plain `id`
PKs, **no CHECK/DEFAULT clauses** (Room TableInfo validation crashes
launch on mismatch — §8). Schemas exported to `app/schemas/*/[1-4].json`
and consumed by `MigrationTest` (androidTest).

DAOs: `CourseDao/SessionDao/FixedBlockDao` (`CourseDaos.kt`),
`TaskDao/HabitDao/PlanDao/StudyLogDao/ChellehDao/SettingsDao`
(`TaskDaos.kt`), `AiDao` (`ai/data/AiEntities.kt`).

### 2.4 Hilt (`di/AppModule.kt`, `ai/di/AiModule.kt`)

`HamdarsApp` (`@HiltAndroidApp`) injects `ChellehService` (cold-start
`evaluateAll()`) and `LocalAiProvider` (`onTrimMemory` unload).
`DatabaseModule`: singleton Room DB + 10 DAO providers. `ClockModule`:
binds `DefaultAppClock→AppClock`, `DefaultChellehSettingsStore→
ChellehSettingsStore`. `AiModule`: `FileApiKeyStore→ApiKeyStore`,
`RemoteConfigProvider` lambda (reads `remoteConfig()`), `AiRouter`
wrapping local+remote with `modeProvider={settings.mode()}`.
`PomodoroController.Deps` entry point exposes DAOs/settings/clock to the
timer object.

### 2.5 AppClock (`core/time/AppClock.kt`)

**No class may call system time directly** (`LocalDateTime.now()`,
`System.currentTimeMillis()`, …). `interface AppClock { now():
LocalDateTime; today() = now().toLocalDate() }`; `DefaultAppClock`
honors a debug `hamdars_debug_clock/fake_now` ISO override (malformed →
system time, never crash). Sole exception: `PomodoroController` uses
`SystemClock.elapsedRealtime()` for monotonic countdown math while dates
still come from the clock.

### 2.6 Notification channels (`HamdarsApp`)

`deadlines` (ددلاین تسک‌ها, HIGH), `classes` (یادآوری کلاس‌ها),
`pomodoro` (تایمر پومودورو, LOW), `daily_summary` (خلاصه روزانه, LOW),
`chelleh` (عادت‌های چله‌ای), `webremote` (کار با مرورگر, LOW).

## 3. Domain + services

### 3.1 Enums (`core/model/Enums.kt`)

`SessionType{LECTURE,LAB,TUTORIAL}`, `TaskType{ASSIGNMENT,LAB_REPORT,
EXAM_PREP,PROJECT,OTHER}`, `TaskPriority{HIGH,MEDIUM,LOW}`,
`TaskStatus{TODO,IN_PROGRESS,DONE}`, `FixedKind{SLEEP,MEAL,COMMUTE,
OTHER}`, `PlanSource{AUTO,MANUAL}`, `PlanStatus{PLANNED,DONE,SKIPPED}`,
`StudySource{POMODORO,MANUAL}`, `ChellehMetric{TIME,QUANTITY}`,
`BiteKind{SMALL,SPECIAL,EMERGENCY}` (SMALL always available),
`ChellehStatus{ACTIVE,COMPLETED,FAILED}`,
`GrowthStatus{ACTIVE,GRADUATED,ARCHIVED}`,
`PomodoroEngine.Phase{WORK,SHORT_BREAK,LONG_BREAK}`.

### 3.2 AutoPlanner (`core/plan/AutoPlanner.kt`, pure/deterministic)

Constants: chunks 50 min, min gap 30 min, book ≤80% of free time, max 2
consecutive chunks of the same task. Task order: overdue first, then
dueAt asc, priority (HIGH first), course credits desc, estimate asc.
Estimates scale by `CourseRules.studyWeight` (0–1cr ×1.0, 2cr ×1.25,
3cr ×1.5, 4+cr ×1.75). Free gaps = day window minus merged busy/kept
blocks. First-fit placement; a chunk placed past its dueAt is flagged
`atRisk` (red in UI). 3-credit courses auto-pair a second session at
`(day+2)%7` (`CourseRules`: Sat→Mon, Sun→Tue, Mon→Wed, Tue→Thu,
Wed→Fri, Thu→Sat, Fri→Sun).

### 3.3 Chelleh engine (`core/chelleh/ChellehEngine.kt`, pure)

One chelleh = 40 consecutive successful days. Rules: R2 one bite/day,
same-day edits until midnight; R3 quotas (SPECIAL 7, EMERGENCY 1 per
chelleh, SMALL unlimited); R4 a missed day FAILS the chelleh and a new
attempt starts at day 1 (history kept); R5 yesterday backfillable as
SMALL until 12:00 when grace enabled; R6 day 40 completes → next chelleh
prefilled (TIME +5.0, QUANTITY +25% rounded to 0.5); R7 next chelleh
capped at finalValue → habit GRADUATES; R8 reset reuses first-attempt
values (`small ?: final/2`, `emergency ?: small/4`); R9 wizard order
`final > small > special > emergency > 0`, start date not in future.
`checkIn` returns `Ok(kind, chellehCompleted)` or
`Rejected(PAST_DAY_IMMUTABLE | QUOTA_EXHAUSTED | INVALID_STATE)`;
`evaluate` scans startDate..(today-1, or today-2 before noon with grace)
→ `Healthy | Failed(firstMissedDate) | Completed(...)`.
`ChellehFormat`: TIME → `«۵ دقیقه مطالعه»`, QUANTITY → `«N واحد»`
(`٫` decimal separator, Persian digits).

### 3.4 Time + format (`core/time`, `core/format`)

`JalaliDate`: jalaali-js port; `fromGregorian/toGregorian`,
`iranDayOfWeek = (dayOfWeek.value+1)%7`, `WEEKDAYS شنبه..جمعه`.
`PomodoroEngine`: after every 4th WORK → LONG_BREAK else SHORT_BREAK;
`format(sec) → "MM:SS"`. `Countdown.text`: overdue → `«N روز عقب
افتاده»`/`«عقب افتاده!»`; else `«امروز!»`/`«فردا»`/`«N روز مونده»`.
`PersianDigits`: Latin↔Persian digit conversion, `time(minutes) →
"HH:MM"`, `toLatinDigits` normalizes Persian AND Arabic digits (call it
before parsing any user input). `Motion`: scale durations by system
animator setting; MICRO 150 / STANDARD 220 / EMPHASIZED 300 ms.
`WeeklyReport`: Jalali Sat..Fri week; sums study minutes per course,
counts created/done/missed tasks, per-habit streak (consecutive days
back from latest check) and percent of weekly target.

### 3.5 QuickAddParser (`ai/parse/QuickAddParser.kt`, never crashes)

Normalize Arabic `ي/ك`. Date: `پس‌فردا→+2`, `فردا→+1`, `امروز→today`,
else next strict-future weekday (`شنبه..جمعه`), else today. Time:
`ساعت H[:MM]` preferred else `H:MM`, `H 0..23`, default `23:59`.
Type: `گزارش کار→LAB_REPORT`, `آزمون/امتحان→EXAM_PREP`,
`تکلیف/تمرین→ASSIGNMENT`, `پروژه→PROJECT`. Priority: `فوری/مهم→HIGH`.
Title = cleaned remainder. Example: `«تکلیف ریاضی فردا ساعت ۱۴:۳۰
فوری»` → title ریاضی, ASSIGNMENT, tomorrow 14:30, HIGH.

### 3.6 Services (validation + side effects live here)

- `TaskService`: `createTask(TaskDraft)` (require non-blank title,
  estimate>0), `setStatus` (DONE sets completedAt + cancels alarms;
  reopen reschedules), `updateTask` (revalidates + rebuilds alarms),
  `deleteTask` (cancels alarms). Every mutation keeps deadline alarms
  consistent — callers never touch the scheduler.
- `PlanService`: `generateDaily/Weekly` (busy = sessions + fixed blocks
  incl. overnight wrap; kept = MANUAL or pinned chunks; delete AUTO
  range → insert placements as `AUTO/PINNED=false/PLANNED`), `setPinned`
  (survives regen), `move/resize` (become MANUAL), `setStatus/delete`.
- `ChellehService`: `createHabit` (+ first ACTIVE chelleh), `checkIn →
  String?` Persian error or null (`«عادت پیدا نشد»`, `«چله فعالی وجود
  ندارد»`, `«روزهای گذشته قابل ثبت نیستن»`, `«سهمیه این نوع لقمه تموم
  شده»`, `«وضعیت چله نامعتبره»`), `uncheck` (today only:
  `«فقط امروز می‌تونی ویرایش کنی»`), `graceBackfill`,
  `evaluateAll` (R1 rollover), `completeChelleh` (R6/R7 incl.
  graduation), `failHabit` (R4/R8 new attempt).
- `ReminderScheduler`: alarm actions `FIRE_DEADLINE` (extras
  taskId/offsetHours/reqCode), `FIRE_CLASS`, `FIRE_SUMMARY`,
  `FIRE_CHELLEH`, `RESCHEDULE`. Request codes: `100000 +
  taskId*8 + offsetIndex` (deadlines), `200000 + sessionId` (classes),
  `300000` summary, `400000` chelleh, `310000` daily refresh. Exact
  (`setExactAndAllowWhileIdle`) when `SDK<31 || canScheduleExactAlarms`,
  else 10-minute window fallback. `scheduleAll()` rebuilds everything
  (called on launch, boot, import, refresh).
- `ReminderReceiver`: renders each alarm to its channel (deadline body
  `«TITLE» تا N ساعت دیگه...`, class body with نوع/ساعت/lead, morning
  summary of today's classes + due tasks, evening chelleh nudge listing
  habits missing today's bite), skips when notifications disabled, never
  crashes (`onReceive` try/catch), self-reschedules summary/nudge.
  `BootReceiver`: `BOOT_COMPLETED` → `scheduleAll()` (alarms resume on
  first unlock; pre-unlock DB unreadable — by design).
- `BackupService`: `exportJson` (top-level keys: version, exportedAt,
  courses, sessions, tasks, fixed_blocks, habits, habit_checks,
  plan_chunks, study_logs, growth_habits, chellehs, daily_bites,
  settings, ai_settings, ai_remote_config, ai_local_model, ai_history
  (last 100), ai_suggestions). `preview` counts per section, per-key
   `«بخش «key» در فایل خراب است»` on corruption. `importJson`:
   version check → parse EVERYTHING → FK sanity (sessions→courses,
   chellehs→growth, bites→habit+chelleh) → write a safety copy of the
   current DB via `SafetyBackupStore` (Part C — produced inside, no
   caller pre-export) → single transaction
  (clear all, re-insert preserving ids) → `scheduleAll()`. Replace-all,
  never partial.
- Backup compatibility (item 3): fixtures `test-evidence/fixtures/
  backup_v{1,2,3,4}.json` + `BackupCompatTest` (androidTest, all green).
  Backup versions shipped 1→2→4 (no v3 backup ever existed; the v3
  fixture is a faithful v2+chelleh-settings reconstruction, labeled).
  v6 export adds `vocab_decks/cards/review_logs` (+course attributes
  since v5, AI tables since v4, Chelleh tables since v2).

  | import ↓ | result on current code |
  |---|---|
  | v1 (M6 base keys) | base tables restored; courses normalized to importance/difficulty 3, volumePages 0; settings/AI/vocab fall back to defaults |
  | v2 (+Chelleh rows) | + growth habit/chelleh/bite restored |
  | v3 (v2 + chelleh settings) | custom `chellehGraceEnabled`/`chellehNudgeTime` pass through untouched |
  | v4 (+AI rows) | AI settings/remote/local/history/suggestions restored |
  | v5 (v4 + course attrs) | restored as-is (covered by `VocabBackupTest` minimal shape) |
  | v6 (current) | byte-identical roundtrip (covered by `VocabBackupTest`) |
- Pomodoro: `PomodoroState` (SharedPrefs snapshot: phase, endAt,
  remaining, total, taskId, completedWork, running). `PomodoroController`
  (`start` WORK snap, never clobbers a running cycle; `pause/resume/
  skip` (no log) `/reset`; `finishPhase` writes `StudyLog(minutes =
  totalMs/60000 ≥ 1, source POMODORO)` only for completed WORK;
  `rearmAfterRestart`). `PomodoroService` (FGS id 3001, CountDownTimer
  ticker on main looper, `START_STICKY`, onCreate restores + catches up
  finished phases). Remaining time derives from persisted `endAtMillis`,
  so counting survives app kill. Debug second-overrides supported.

## 4. UI + navigation

### 4.1 Graph (`ui/HamdarsNavApp.kt`)

4 bottom tabs (instant switch, no transitions): `today امروز`,
`timetable برنامه هفتگی`, `tasks تسک‌ها`, `more بیشتر`
(`launchSingleTop`, state save/restore). Sub-routes: `courses`,
`course/{id}` (String→Long, no navArgument), `fixed`, `habits`
(with `onAddGrowth`/`onOpenGrowth`), `chelleh/wizard`,
`chelleh/{id}` (LongType), `report`, `backup`, `about`, `settings`,
`webremote`, `ai-settings`, `pomodoro?taskId={taskId}` (default -1),
`guide`. Overlays above NavHost: launch gate, `WhatsNewSheet`,
coach marks. `MainActivity`: edge-to-edge, notification permission on
33+, `scheduleAll()`, pomodoro kill-restore, `HamdarsTheme{HamdarsNavApp()}`.

### 4.2 Screens (one paragraph each — ViewModel + UI)

- **Today**: combines sessions/blocks/chunks/tasks/habits/growth into a
  timeline + deadline rows + habit checkboxes + growth bite buttons;
  FAB `تسک جدید`; planner buttons + at-risk red banner; pin/done/skip/
  delete/move/resize chunk actions; creates tasks via `TaskService`.
- **Tasks**: `QuickAddBar` (§5 ladder UI) + filter chips (status/type/
  course) + sorted rows (overdue first, DONE last) + `TaskDetailDialog`
  (watch pomodoro state; start/show timer, done/reopen, edit, double-
  confirm delete) + `TaskFormDialog` (course chips, Jalali مهلت + time,
  priority chips, stepper 15–240 min, quick-add prefill by exact course
  name, default tomorrow 18:00).
- **Timetable** (live file is `ui/screens/timetable/TimetableScreen.kt`;
  `ui/screens/TimetableScreen.kt` is a dead placeholder): shared
  vertical scroll for time gutter + day columns (120dp, Fri hidden if
  empty), hours 6–22 expanding to sessions, overlap yellow banner,
  `SessionBlock` tap→course, long-press→`حذف کلاس` confirm.
- **Courses/CourseDetail**: list (FAB `درس جدید`, total credits) +
  detail (color header, session rows, unconditional FAB); course form
  (name, color picker, professor, 0–24 credits, notes); session form
  (day chips, type, start/end ≥15min, auto-pair checkbox for 3cr);
  3cr saves create the `(day+2)%7` mate + reminders; deleting one half
  deletes both.
- **Pomodoro**: 1s tick ring, `تمرکز/استراحت کوتاه/بلند/آماده‌ای؟`,
  `دوره N از ۴`; start/pause/ادامه/skip/reset; background note.
- **Settings**: staged edits + save (`پایان روز باید بعد از شروع روز
  باشد` guard); day window, pomodoro minutes, class lead, deadline
  offsets CSV, 2 notification switches, battery-whitelist row, Persian
  digits toggle, chelleh grace + nudge time, semester Jalali pickers.
 - **Backup**: export to `Downloads/HamDars/hamdars-backup-<today>.json`
   + share sheet; import via file picker → `describeFa` summary dialog
   (`N درس، N کلاس، N تسک، …`) → automatic internal safety copy then replace.
- **WeeklyReport**: Sat..Fri bars per course + counts + habit percents.
- **Habits**: simple habits (name, 1–7/week stepper) + growth rows
  (`emoji چله N — روز D از ۴۰`), FAB kind picker, cascade delete.
- **FixedBlocks**: name + 7 day chips (xor) + kind + start/end (overnight
  allowed, default 22:00→7:00).
- **ChellehWizard** (6 steps: name→metric→final→bites→start→review):
  per-step Persian validation + `ChellehEngine.validateWizard` on save.
- **ChellehDetail**: progress ring day/40, today card with 3 bite
  buttons + quotas (`ویژه N از ۷`, `اضطراری N از ۱`) or undo, params,
  streak, bite history.
- **AI Settings / QuickAdd**: §5.9 below.

### 4.3 Theme (`ui/theme`)

Vazirmatn 400/500/600/700 (bundled `R.font`, OFL) — the only family.
**No dynamic color; `LocalLayoutDirection` forced RTL.** Spacing
`4/8/12/16/24/32/48` (DESIGN_SPEC §4).

**Direction «حاشیه‌نویس» (2026-09-27) — supersedes the v3 "Blossom" tokens.**
The app is a well-kept paper notebook: warm paper, ink hierarchy, green study
marks, restrained terracotta. Source of truth is
`docs/design/HamDars_Hashiynevis_Design_Package/` — `DESIGN_SPEC.md` + `BUILD_PROMPT.md`
for tokens, `mockups/*.html` as the per-screen pixel reference, and
`assets/*.svg` for the empty-state language. Files: palette `Theme.kt`, shapes
`Shape.kt`, motion `Motion.kt`, type `Type.kt`, semantic `DesignTokens.kt`.

| Role | v3 (retired) | حاشیه‌نویس light | حاشیه‌نویس dark |
|---|---|---|---|
| primary | `#2D6A4F` | `#315A4A` | `#9ED2B8` |
| background | `#FAF8F5` | `#F7F3EB` paper | `#171A18` |
| surface | `#FFFFFF` | `#FFFCF6` | `#202420` |
| secondary | `#A47148` | `#8D4A2F` terracotta | `#E3A78A` |
| tertiary | `#A44A3F` (urgency) | `#6C657A` | `#C9C0D5` |
| error | `#B3261E` | `#A64032` | `#FFB4A8` |

Terracotta is **promoted from urgency-only to a real secondary** (DESIGN_SPEC
§1 "restrained terracotta warnings"), which is why ordinary UI carries warm
accents. The full M3 surface-container ramp (Lowest→Highest) is now defined —
the paper canvas needs five tonal steps, not v3's three. Type is denser:
display 30/38, headline 24/32, title 18/28, body 15/25 (×1.67), label 13/20,
plus `numeralHero` 42/44. Shapes: row 12, card 18, hero 22, sheet 28, chip 999,
FAB 18, control 14. Motion: 120/180/300/350ms with `springTactile(.78, 520)`
and `springSoft(.9, 280)`. Deadline urgency is a four-bucket ramp (normal /
soon / urgent / overdue) that **never relies on colour alone** — each bucket
carries an icon and an explicit Persian word.

The persistent signature is a 4dp right-edge margin rule with 8dp ticks
(`HamMarginRule`), structural rather than decorative.

**Contradiction in the package, resolved on evidence.** Three source files
disagree on the light muted-text colour: `DESIGN_SPEC.md` `#6F756F` measures
**4.26:1** on the paper background — it *fails* the WCAG AA that the same
document mandates — `BUILD_PROMPT.md` `#424741` gives 8.59:1, and the mockups'
own `--muted` `#5C635E` gives 5.58:1. We ship **`#424741`**;
`TokenContrastTest` fails loudly if the DESIGN_SPEC value is restored, and
says why. (Dark: BUILD_PROMPT's `#D7D9D4` at 12.33:1 over the spec's `#C1C0BA`
at 9.62:1 — both pass, so the stronger paste-ready value is used.)

**Unforced deviation:** the mockups use Material Symbols Rounded; the app ships
`material-icons-extended`. The icon set is deliberately unchanged — swapping it
is a dependency and accessibility change, not a styling one.
Shared kit (`ui/kit/FormKit.kt`): bottom-sheet form, section labels,
inline (never modal) errors, chip rows, stepper, more-options toggle.
`ConfirmDialog` (red confirm), 8-color course palette, `EmptyState`
flat art, time pickers (hour + :00/:15/:30/:45), Jalali date picker
with round-trip validation.

### 4.4 Onboarding

Fresh install → 5-slide `WelcomeCarousel` (`رد کردن`, dots,
`شروع — افزودن اولین درس` → courses). Existing data → `WhatsNewSheet`
once per version. First visit per tab (Today/Timetable/Tasks/Habits/
More) + first AI use → `CoachMarksOverlay` card (`راهنمای صفحه`,
tips, dots, `رد کردن/بعدی/فهمیدم`). `GuideScreen` (More → راهنما)
replays any tour. All flags in `OnboardingStore` (`commit()`, not
`apply()`); tours carry 2–4 Persian tips each (unit-enforced).

### 4.5 WebRemote screen (`ui/screens/more/WebRemoteScreen.kt`)

Title `کار با مرورگر رایانه`, intro sentence, `روشن/خاموش` switch.
When on: red LAN warning card (cleartext traffic, trusted-home-network
only, sniffable passphrase — «گذرواژه کوتاه + شبکه محلی یعنی فقط شبکه
خانگی»); `نشانی مرورگر` card (`با کابل: http://localhost:51216`,
`با وای‌فای: http://<lanIp>:51216`, cable hint `adb forward
tcp:51216 tcp:51216`, session note that every stop/start needs a fresh
browser login); `گذرواژه` card (masked field + `نمایش/پنهان` toggle,
`ذخیره گذرواژه`, inline errors, save note that old sessions die);
`نگه‌داری خودکار` card (auto-stop toggle default ON, remaining
«خاموشی خودکار تا N دقیقه دیگر», cumulative «تلاش ناموفق: n» +
«پاسخ قفل موقت: m» + live lockout countdown); red warning that anyone
with address+passphrase can view/edit. The ON switch refuses without a
saved passphrase («اول گذرواژه را ذخیره کن، بعد روشن کن.»). When off:
`خاموش است و هیچ درگاهی باز نیست...`.

### 4.6 Conventions (hard rules)

- RTL forced app-wide; use `AutoMirrored` icons, `‹` chevrons.
- **Primary action position depends on the surface** (amended 2026-09-27). In a
  row the user *scans* — bottom nav, lists, a settings list — the primary goes
  **LAST** in reading order (leftmost in RTL). In a **confirmation** — a chat
  action card, a dialog — the primary goes **FIRST**, rightmost, per mockup
  `18-chat.html` `.action-actions` (a 3-column grid whose first cell is the
  confirm button). See `docs/design/DECISIONS.md` §9.
- Persian digits/times/dates everywhere via `PersianDigits`/`JalaliDate`;
  `toLatinDigits()` before parsing.
- Plain Persian wording, no transliterated jargon (کارها not تسک‌ها in
  new surfaces, کلید دسترسی not توکن, نشانی not آدرس).
- `tooling/audit_strings.py` (exit 0 required): forbids Arabic letters
  `ي ك ة أ إ ؤ` (`ئ` explicitly allowed), Arabic words
  (`إلغاء/حفظ/إضافة/حذف أمن`), and non-ZWNJ spellings (`میخواهم`,
  `میشود`, `نمیباشد`, …). Scans `app/src/main` + `debug` `*.kt/*.xml`.

> **2026-09-27 round:** the agentic-AI round added **no dependency at all** — the
> table in §2.1 is unchanged and that is the evidence. `okhttp` and
> `kotlinx-serialization` were specified and rejected: neither is in the Gradle
> cache (`com.squareup.okhttp3` and `okio` do not exist), so both would break the
> mandatory `--offline` build, and neither was needed — `java.net.Proxy` is in the
> JDK and Gson was already a dependency. `androidx.security:security-crypto` was
> also already present.

## 5. AI module (`ai/`)

### 5.1 The ladder (only entry: `AiAssistant`)

1. **Rule parse, always, instant**: `QuickAddParser.parse(sentence,
   today)` (§3.5). 2. **Sanitize**: strip controls, trim, empty→
   `BlockedByPolicy` (no provider call, no history); truncate to 500
   chars. 3. **AI refine** (only if mode ≠ NONE): system prompt
   (`nlTaskParse(today)`: persona, strict-JSON schema, today, Jalali
   form, type mapping, no guessing) + user prompt (`جمله کاربر: «…»` +
   optional `نام درس‌های موجود: …، …`) via `AiRouter` (60s timeout);
   history records digest-only success/failure with elapsed ms. 4.
   **Merge** (pure, unit-tested): AI fills gaps; **rule values are the
   floor — including dueAt** (small models hallucinate dates); AI keeps
   courseName/notes. 5. UI falls back to rule draft when refine is
   null; **nothing is saved until the user confirms the form**.
   Suggestion lifecycle: every shown draft logs PENDING
   (`{source,title,type,dueAt,priority,estimateMinutes,courseName}`,
   never raw text); superseded→DISMISSED; user `بی‌خیال`→REJECTED;
   form saved→ACCEPTED + taskId; form dismissed→DISMISSED — each gated
   on still-PENDING (exactly-once).

### 5.2 Router, modes, errors (`ai/provider/`)

`AiMode{NONE,LOCAL,REMOTE}` (default NONE = AI hidden).
`AiCapability{NL_TASK_PARSE,…}` (only NL_TASK_PARSE wired).
`AiRequest(capability,systemPrompt,userPrompt,maxTokens=512,
temperature=0.2,timeoutMs=60000)`. `AiRouter(modeProvider,local,
remote)`: NONE→`NotConfigured`; else `withTimeout`; timeout→`Timeout`,
cancel rethrown, anything else→`Network`. (`.mode` throws by design;
use `activeMode()`.) `AiError`: NotConfigured, ModelNotLoaded,
Oom, Timeout, Network, BadEndpoint(404), Auth(401/403), RateLimited
(429), Server(5xx), MalformedResponse, BlockedByPolicy, Cancelled.
Persian map: `تنظیم نشده / مدل بارگذاری نشده / حافظه کافی نیست /
مهلت تمام شد / خطای شبکه / آدرس یا نام مدل درست نیست (۴۰۴) / کلید
نامعتبر است (۴۰۱/۴۰۳) / محدودیت نرخ (۴۲۹) / خطای سرور (۵xx) / پاسخ
نامعتبر بود / توسط سیاست امنیتی رد شد / لغو شد`.

### 5.3 Consent gate (`ai/settings/AiSettingsRepository.kt`)

`CONSENT_VERSION=2`. Effective mode demotes unconsented REMOTE→NONE on
every read; `setMode(REMOTE)` refuses without consent. UI checkbox
`با فعال‌سازی موافقم` stamps version+time, explains what is sent
(sentence + today + course names if allowed, key stays encrypted
on-device, revocable) and only then enables REMOTE.

**The `sendCourseNames` promise is now enforced in code** (fixed 2026-09-27).
`AiSafetyPolicy.outgoingCourseNames()` / `courseNamesAllowed()` read the *persisted*
toggle, and both outgoing payloads go through them: `refineWithAi` passes the
allowlisted names, and `adviseStudy` takes structured snapshots and builds its own
context with `StudyAdvisor.buildContext(includeCourseNames = …)`. With the toggle
off the advisor returns `BlockedByPolicy` **without calling the provider** and
`WeeklyReportScreen` answers with the on-device `fallbackSummary`. Before the fix
the toggle had zero callers and every prompt carried course names unconditionally.

### 5.4 Remote provider (`ai/provider/RemoteAiProvider.kt`)

Zero-dep `HttpURLConnection` on IO dispatcher via the shared `CappedHttp`
(§5.10, which also serves the models GET), cancel disconnects the socket, no
redirects (never leak `Authorization`). `POST
{baseUrl}/chat/completions` (normalize: trim, strip `/`, append path
unless present), `Authorization: Bearer <key>`, JSON body
(model, system+user messages, max_tokens, temperature); connect 15s,
read = min(timeoutSeconds,300)s; 1MB response cap. Endpoint validation:
empty→`نشانی پایه خالی`; non-http(s)→`باید با http(s) شروع شود`;
bad host→`معتبر نیست`; userinfo/query/fragment→`نباید … داشته باشد`;
`http://` shows an insecure warning. Status map: 200→parse
`choices[0].message.content` (blank→MalformedResponse); 401/403→Auth;
404→BadEndpoint; 429→RateLimited; 5xx→Server; else→Network; no
key→Auth; socket timeout→Timeout. Proven against a local OpenAI-
compatible gateway at `http://localhost:20128/v1` (needs
`adb reverse tcp:20128 tcp:20128` from the PC side).

#### Loopback-only cleartext is a decision, not an oversight

`res/xml/network_security_config.xml` sets
`base-config cleartextTrafficPermitted="false"` and then permits cleartext for
**`127.0.0.1`, `localhost` and `10.0.2.2` only** — addresses that by construction
never leave the device. This is deliberate on two counts:

1. **The tunnel is the boundary.** The supported AI setup is a local tunnel (a VPN
   or a `localhost:PORT` forwarder) that owns authentication and transport
   security; the app only ever holds `host`/`port`/`type` (§5.9). Loopback is where
   that tunnel terminates, so loopback is the one place cleartext is harmless.
2. **Everything real stays HTTPS-only.** A real provider, gateway or proxy on a
   real network still cannot be reached over `http://`, so the API key cannot be
   sent unencrypted to a third host, and
   `RemoteAiProvider.isInsecureHttp` keeps warning when a non-loopback `http://`
   address is typed.

**LAN `http://` for a self-hosted Ollama is explicitly REJECTED for now** (owner
decision, 2026-09-27) and is **not** a bug to be quietly fixed. Reaching an Ollama
on the owner's LAN over plain HTTP means the key and every prompt cross a network
in the clear, and a device that is on coffee-shop Wi-Fi would then be willing to do
it. Enabling it is a real security tradeoff and therefore an **explicit owner
decision**, not a default that drifts in through a network-security edit. If it is
ever wanted, the honest shape is a scoped, user-visible switch (or a per-host
allowlist with a cleartext warning) — never a blanket LAN exception.

`adb reverse` carries no traffic on the current test device (verified over both
`127.0.0.1` and `::1`), so the on-device end-to-end fetch is **device-unverified**
while remaining **loopback-verified** in unit tests. Widening cleartext to the LAN
to work around that is exactly the change this section rejects.

> Limitation (item 2, 2026-09-22): `adviseStudy` latency has NOT been
> tuned — the owner's gateway was unreachable (502, no listener) with the
> D3 key/model items still open, so no authenticated <30s measurement
> exists; the mock answers instantly and proves nothing about timing.
> Current tuning stays `maxTokens=1024` / 90s timeout, locked by
> `AdviseStudyTest`. v2 = streaming responses (no full-body wait).

### 5.5 Local provider (`ai/provider/local/LocalAiProvider.kt`)

Model contract: file `model.task` in `filesDir/models`; SAF import
(empty→`فایل خالی است`; needs size+200MB free else `فضای کافی نیست`;
SHA verified only if provided) → READY, else FAILED (`فایل مدل خراب
است`). Guards: READY+file, 1GB free RAM else Oom, 5-min idle unload,
unload on critical trim. **Session budget = max(request, 1024)**
(input+output share it); `fitPrompt` truncates the user part keeping
256 output tokens free (chars/2 conservative estimate; system too big
→ graceful MalformedResponse **without touching native** — this
MediaPipe build SIGABRTs on over-budget input). Engine: single loaded
model (reload on file/budget change), TopK 40 / temp 0.2, session
closed per call; blank→MalformedResponse; OOM→unload+Oom; other
exception→unload + mark row FAILED + ModelNotLoaded; cancel rethrown.
Lazy load on first inference only. Proven with Qwen2.5-1.5B-Instruct
q8 `.task` (1.6GB, ~19s warm refine on A54, ~2.2GB resident).
Keystore-backed `EncryptedSharedPreferences` holds the remote key
(never Room/logs); legacy plaintext/AES files migrate-then-delete.

### 5.6 Debug receivers (debug builds only)

`AI_SEED_MODEL` (`AiSeedReceiver`): push a file to
`/data/local/tmp`, broadcast with `--es path …` → copies into the
store as READY + forces LOCAL. `AI_SELF_TEST`: `--es text "…"` runs
rule+refine, logs to `HamdarsAi`, saves nothing. `FakeClockReceiver`
pins `AppClock.now()` for deterministic tests.

### 5.7 AI Settings UI

Mode chips `خاموش/روی دستگاه/از راه دور`; remote section (endpoint,
model, course-names toggle, `ذخیره اتصال`, masked key save/delete,
`تست اتصال` → `اتصال موفق بود ✅` / `ناموفق: …` / `لغو شد`, and
`انتخاب از فهرست مدل‌های سرویس`); proxy section (§5.9); local
section (SAF import, space note `~۱٫۵GB`, READY/FAILED states).
QuickAdd bar: `افزودن سریع: «فردا ساعت ۱۴...»` → instant draft preview
→ `تایید و ویرایش در فرم` / `بی‌خیال` / optional `بهبود با AI`.

### 5.8 Agent layer (`ai/agent/`) — added 2026-09-27

`AiTool` (9 tools), `ToolSpec` (Persian title/description + a `FieldType`/`options`
parameter schema that doubles as the future model tool-calling contract),
`ToolArgs` (typed reads over a Gson `JsonObject`, so a wrong-typed field becomes a
named `ToolArgError` rather than a `ClassCastException` three frames deep).

**Two phases, and that is the whole invariant.** `AiActionExecutor.propose()`
validates, resolves references, writes ONE `ai_suggestions` row in PENDING and
returns `RequiresConfirmation`; it performs nothing. `confirm()` is the only path
that mutates and refuses unless the row is still PENDING, so a double-tap cannot
create a task twice. This *reuses* the shipped quick-add lifecycle
(§5.1) rather than adding a second source of truth about whether the user agreed.

Queries (`AiQueryExecutor`: `GET_TODAY`, `LIST_TASKS`, `GET_COURSE_INFO`,
`GET_WEEKLY_REPORT`, `GET_VOCAB_PROGRESS`) are read-only, bounded at 12 rows, and
print Persian digits and a Jalali week range. Actions (`CREATE_TASK`,
`UPDATE_TASK`, `DELETE_TASK`, `ADD_HABIT_CHECK`) go through `TaskWriter` /
`HabitChecker` — narrow interfaces `TaskService` / `ChellehService` satisfy via
adapters declared on the AI side, so `service/` never imports `ai/`. DAO access in
the executors is read-only and exists only to resolve `taskId` → entity. Only
`DELETE_TASK` is `destructive`.

`AiNavigationEffect` (vocab review, pomodoro, task form) covers what an agent
cannot do headlessly: `VocabService` has no `startSession`, and `PomodoroController`
needs a `Context` + `CoroutineScope` + a `schedule` lambda.

`EnhancedPersianParser` (`ai/parse/`) wraps `QuickAddParser` — never replaces it, so
the two cannot disagree about a date — and adds multi-intent splitting on a
*standalone* «و»/«،», «آخر هفته»/«هفته بعد», «۳ جلسه» → 3 × `CHUNK_MINUTES`,
«کار ثانیه»→MEDIUM / «بعداً»→LOW, and fuzzy course matching scored as course
*coverage*. Pure and JVM-only, so it works with the AI off.

`AiActionConfirmPresenter` + `AiActionConfirmation` are the confirmation surface.
The presenter is pure (labels read from `ToolRegistry`); the composable holds no
text. RTL: dismiss is placed before confirm in one hand-built `Row` so the primary
action lands last in reading order (§4.6), and field labels come first so they sit
on the right.

### 5.9 Proxy (`ai/proxy/`) — added 2026-09-27

`ProxyConfig` is pure: `(type, host, port, user, password) → java.net.Proxy?`.
`NONE` yields no `Proxy` object at all, and invalid settings resolve to null so a
typo cannot take the AI down. **SOCKS5 credentials are refused on purpose**:
Android has no per-connection SOCKS authenticator and `java.net.Authenticator` is
JVM-global, so accepting them would leak the password to every socket in the
process. Settings live in their own `EncryptedSharedPreferences`
(`hamdars_ai_proxy`) — encrypted because a proxy may carry a password, separate so
network plumbing stays out of the backup. **No Room table, no migration, no
`BACKUP_VERSION` bump.**

HTTP-proxy auth is a single process-wide `ProxyAuthenticator` installed in
`HamdarsApp.onCreate`, because Android's `Authenticator` has **no `getDefault`**
(verified against `android-34`) so set/restore-per-call is impossible. It answers
**PROXY challenges only**, so the origin server can never be handed the proxy
password. A connect failure through a proxy is `AiError.Proxy`, not `Network`.

#### Scope, stated explicitly (owner decision, 2026-09-27)

The supported configuration is **an unauthenticated proxy reached over a localhost
tunnel** — the tunnel (a local SOCKS/HTTP client such as a VPN or a
`localhost:PORT` forwarder) owns authentication and transport security, and HamDars
only ever holds `host`/`port`/`type`.

- **HTTP proxy with basic auth is supported**, as described above.
- **SOCKS5 with a username/password is explicitly OUT OF SCOPE** and is *refused at
  input* (`ProxyProblem.SOCKS_CREDENTIALS_UNSUPPORTED`) rather than ignored. The
  platform reason is already recorded above: there is no per-connection SOCKS
  authenticator and `java.net.Authenticator` is JVM-global, so accepting the
  credential would hand it to every socket in the process. The user-facing reason is
  the scope decision: a localhost tunnel removes the need for it.
- This is a **narrowing of scope, not a bug fix**. If authenticated SOCKS5 is ever
  wanted, it needs a real design (a proxy client that speaks SOCKS itself, not
  `java.net.Proxy`), not the removal of one guard.

**The 407 round trip is UNVERIFIED.** A live proxy returning
`407 Proxy Authentication Required` has never been exercised end-to-end on a device;
the `ProxyAuthenticator` path is reasoned from the platform API and unit-tested, not
observed. It stays in STATUS §3 until a real authenticated proxy is tried. Related,
also unverified: the in-app "test connection" affordance cannot be trusted as proof,
because it probes reachability rather than an authenticated tunnel.

### 5.10b Chat (`ai/chat/`, `ui/screens/chat/`) — added 2026-09-27

«گفتگو با همیار», built against mockup `18-chat.html`. REMOTE-only (§7b.7).

**The model never runs the app.** `ChatViewModel.send()` sanitises, then
`EnhancedPersianParser` (pure, offline) parses; a clause that maps to a tool goes
through `AiAgentExecutor.toResolvedToolCall` → `propose`, which writes a PENDING
`ai_suggestions` row and returns `RequiresConfirmation`. The conversation card is
a *proposal*. The provider is asked to **talk** only when the parser found nothing
to do, so rule-based Persian parsing stays the authority on what will happen.

The three card buttons: `accept` (the only mutation, still exactly-once),
`decline` (REJECTED, nothing performed), `edit` → `AiNavigationEffect.OpenTaskForm`
with the proposal as prefill — marked *Edited*, not *Done*, because the form's own
save path decides the row.

**Session-only, on purpose.** Not a Room entity: `ai_history` stores only a
SHA-256 digest of a prompt (`AiHistoryRetentionTest`), so persisting turns would
break that invariant, and it would mean a migration plus a `BACKUP_VERSION` bump
while the owner's gold backup v6 is pending restore. Room and the backup format
both stay at **6**.

`ChatFormat` holds every user-visible string (chips, Jalali dates, Persian enums,
state titles, the local note) so it is JVM-testable without a DI graph, and the
composable holds none.

### 5.10 Model fetch (`ai/model/`, `ai/http/`) — added 2026-09-27

`CappedHttp` is the HTTP plumbing shared by the chat POST and the models GET: one
1 MB cap, one status→error map, `instanceFollowRedirects = false` (so `Authorization`
is never forwarded to a host the user did not type), one proxy lookup.
`ModelFetcher` GETs `{baseUrl}/models`, appends the path on its own — **not** via
`normalizeUrl`, which appends `chat/completions` — sorts and de-duplicates, caps at
60, and returns a `ModelFetchResult`. The selected id is written to
`ai_remote_config.model`; the list itself is session state and is never persisted.
The picker is a `HamSheet` (a `LazyColumn` inside `HamSheet`'s `verticalScroll`
would throw on infinite height constraints), with `saveLabel = null` so a
close-only sheet shows one button.

#### Response shape, and what is actually verified

The parser is **lenient by design**, because the app is meant to sit in front of
whatever gateway the user happens to run:

- `data[].id` is the **primary and only guaranteed** field. Plain OpenAI
  `/v1/models` returns just `id`, `object` and `created`.
- `data[].name` is accepted as a **fallback** for `id`, because self-hosted and
  proxy gateways (llama.cpp, LM Studio, OpenRouter-style relays) sometimes emit
  `name` instead. A missing/blank `id` entry is dropped, not defaulted to a
  placeholder — a list of unnamed rows is worse than a shorter list.
- `name` is used for **display only**; the selected `id` is what is persisted.
  Sorting is on `display`, case-insensitive, so the list is stable between fetches,
  and de-duplication is by `id`.

**Verified against a loopback server only** (a local stub returning a plain OpenAI
`data[]` body, plus malformed and empty bodies). **No real third-party gateway has
been exercised.** The owner will test one when a gateway is available; until then
this stays in STATUS §3 as unverified, and the specific untested assumption is
narrow: that a real gateway's `data[].id` is the value its own chat endpoint
accepts as `model`. A gateway that lists ids under a different field, or whose
`/models` and `/chat/completions` disagree about the id spelling, would surface
there and not anywhere else.

## 6. WebRemote (M10)

Opt-in HTTP server + single-file browser SPA. Zero new dependencies
(`ServerSocket` + Gson).

### 6.1 Architecture

`WebServer(port 51216, router)`: accept loop on IO scope, cached thread
pool per connection, 10s socket timeout, 64KB header cap, 2MB body cap,
`Connection: close`, `Cache-Control: no-store`. `Router(auth,
onAuthSuccess, onAuthDenied, handler, static, gson)`: `GET /` or
`/index.html` → asset (public, no data inside); `GET /fonts/{name}` →
`font/woff2` (reject `..`/bad names: 400; missing: 404); else must start
`/api/` (404 `چنین نشانی‌ای وجود ندارد`); **Bearer gate** via the
`AuthValidator` seam (`TokenValidator`: per-start token,
`MessageDigest.isEqual`; missing/server-off/wrong → 401
`کلید دسترسی درست نیست`, counted in `AuthCounters`); only
GET/POST/PATCH/DELETE (else 405 `این روش پشتیبانی نمی‌شود`); blank
body → `{}`, malformed JSON → 400 `بدنه‌ی درخواست نامعتبر است`;
trailing slashes stripped, query parsed. A verified Bearer fires
`onAuthSuccess` (resets the idle clock — the ONLY activity signal); a
rejection fires `onAuthDenied(status)` (401s and 429s counted —
and displayed — separately). Public static routes touch neither
callback. **Public login** `POST /api/login {passphrase}` (the only
`/api` route outside the gate; wrong method → 405, malformed JSON →
400): success → `{"ok":true,"data":{"token"}}` + `onAuthSuccess`;
wrong → 401 `گذرواژه درست نیست`; lockout → 429
`چند لحظه دیگر تلاش کن` + `{"retryAfterSec":60}` in the body.
Success →
`{"ok":true,"data":…}`; `WebException(status,fa)` → matching status +
`{"ok":false,"error":fa}`; anything else → 500 `خطای داخلی`;
`FileDownload` bypasses the envelope (backup attachment).
`WebHandler.handle(method,segments,query,body)` is implemented by
`WebApi`, which **reuses app services** (never revalidates):
TaskService (create/update/setStatus/delete), ChellehService
(checkIn/uncheck, error strings verbatim → 400), PlanService
(generate day/week), BackupService (export download), AiAssistant
(parse + gated refine), WeeklyReportBuilder, PomodoroService static
actions + `PomodoroState` reads, DAOs for listing/CRUD,
AppClock/JalaliDate for dates. `WebRemoteController` (singleton): user-chosen passphrase (4–32 Unicode
code points after shared trim-normalize; Persian and Latin allowed; NUL +
controls rejected) stored as SHA-256(random per-install salt + UTF-8) in
Keystore-backed `WebRemoteStore` (never Room/backups/logs, timing-safe
`isEqual` verify); `SessionManager` issues 24-byte SecureRandom hex
session tokens kept MEMORY ONLY (a (re)start, stop or passphrase change
clears them — on start no valid token exists until the first successful
login); global memory-only `LoginRateLimiter` (5 consecutive failed
logins → 60s lockout; attempts inside a lockout never extend it; reset
on expiry, success, stop/start and passphrase change; during lockout even
the right passphrase gets 429 + `Retry-After` semantics via
`retryAfterSec`); idle auto-stop watchdog (30 minutes, setting
default ON in the same store), in-memory 401/429 counters (reset on
start, shown as «تلاش ناموفق: n» + «پاسخ قفل موقت: m» + live
«قفل موقت: N ثانیه دیگر»),
`StateFlow(running,port,lanIp,hasPassphrase,autoStopEnabled,remainingMs,
failed401,failed429,lockoutRemainingSec)` (LAN IP = first site-local
IPv4 via NetworkInterface, no permission), assets from
`assets/webremote/`. The watchdog ticks every
30s on the monotonic clock (deliberate `AppClock` exception, same class
as Pomodoro B1 — `AppClock` is freezable via `SET_FAKE_NOW`); only
successful authentication resets it (valid Bearer; 401s, 429s,
unauthenticated hits and bare TCP connects never do). On expiry the
server + FGS stop and one final local notice («کار با مرورگر خاموش شد»
/ «پس از ۳۰ دقیقه بدون فعالیت، درگاه بسته شد.») is posted. `WebRemoteService` (FGS id 3002,
`CHANNEL_WEBREMOTE`): notification `کار با مرورگر رایانه روشن است /
مرورگر: localhost:51216 • خاموشی خودکار تا N دقیقه دیگر` (remaining
refreshed at most once per minute; «خاموشی خودکار: خاموش» when the
setting is off) + `خاموش` action (stops server, burns token).

### 6.2 Endpoint catalog (all under Bearer auth except public `POST /api/login`)

- `POST /api/login` `{passphrase*}` → `{token}` (400 `بدنه‌ی درخواست نامعتبر است`
  on malformed JSON; 401 `گذرواژه درست نیست`; 429 + `retryAfterSec` when
  locked; never needs a Bearer; a success counts as activity)
- `GET /api/status` → today ISO/Fa/weekday, counts
  (openTasks/courses/habits/growth), pomodoro snapshot.
- `GET /api/today` → date labels, due/overdue open tasks (+course
  names), today's plan chunks, today's sessions, pomodoro.
- `GET /api/tasks?status=open|done|all` (default open).
- `POST /api/tasks` `{title*, type, courseId?, dueAt* (ISO),
  priority, estimateMinutes, notes?}` → created (404 `درس پیدا نشد`
  for bad course; 400 `زمان کار مشخص نیست`; service
  `IllegalArgumentException` → 400 verbatim).
- `PATCH /api/tasks/{id}` `{done}` toggles via setStatus, else field
  patch via updateTask (`courseId:null` unlinks); 404 `کار پیدا نشد`.
- `DELETE /api/tasks/{id}` → `{deleted}`.
- `POST /api/parse` `{sentence*}` → `{draft{title,type,dueAt,
  priority,estimateMinutes,courseName,notes}, aiUsed, aiError?}`
  (400 `متن خالی است`); never saves.
- `GET/POST /api/courses`, `PATCH/DELETE /api/courses/{id}`
  (course color defaults `#4a7fa5`; 404 `درس پیدا نشد`).
- `GET/POST /api/courses/{id}/sessions` `{dayOfWeek 0..6,
  startMinute*, endMinute*, location?, type=LECTURE}` (400s:
  `روز/ساعت شروع/ساعت پایان … مشخص نیست`, `روز کلاس نامعتبر است`,
  `ساعت پایان باید بعد از شروع باشد`); `DELETE
  /api/sessions/{id}` (404 `کلاس پیدا نشد`).
- `GET/POST /api/habits` (target coerced 1..7), `PATCH/DELETE
  /api/habits/{id}`, `POST /api/habits/{id}/check {done}` (today);
  404 `عادت پیدا نشد`.
- `GET /api/growth` (habits + active flag + today bite),
  `POST /api/growth/{id}/checkin {kind=SMALL|SPECIAL|EMERGENCY}`
  (400 `نوع لقمه نامعتبر است`, chelleh errors verbatim),
  `DELETE …/checkin` (uncheck today).
- `GET /api/pomodoro` → `{phase,running,remainingMs,totalMs,
  taskId,completedWork}`; `POST` `{action:
  start|pause|resume|skip|reset, taskId?}` — waits ≤2s for the service
  to apply it (never stale); idle pause/resume/skip → 400
  `تایمر خاموش است`; bad action → 400 `دستور نامعتبر است`.
- `GET /api/report` → week range, total minutes, per-course minutes,
  task counts, habit percents.
- `GET /api/backup` → `hamdars-backup-<today>.json` download.
- `GET /api/plan?date=` → chunks (+task titles);
  `POST /api/plan/generate {scope: day|week}` → `{placed,atRisk,
  emptyTasks}` (400 `بازه نامعتبر است`).
- Shared guards: bad id → 400 `شناسه نامعتبر است`; blank required →
  400 `«X» نمی‌تواند خالی باشد`; bad date/time → 400
  `زمان کار/تاریخ نامعتبر است`; wrong method → 405.

### 6.3 Browser SPA (`assets/webremote/index.html`, ~750 lines, no CDN)

Vazirmatn `@font-face` 400/500/700/800 from `fonts/*.woff2`
(`font-display:swap`). Night-study aesthetic: ink canvas + grain +
lamp glow, amber accent, sidebar (mobile: top tabs), staggered card
entrance, live pomodoro ring, sticky `/` command bar. Views: امروز (hero, today's tasks, تمرکز ring, برنامه,
classes, `خودکار بچین`), کارها (filter seg, dialog with validation),
درس‌ها (N+1 session fetch, dialogs, confirms), عادت‌ها, چله (bite
chips), تمرکز (task link select), کارنامه (bars), پشتیبان (download).
Command bar: parse → `این را بسازم؟` card (`با هوش مصنوعی/ساده`,
`بی‌موعد`) → `بسازش/ویرایش/بی‌خیال`. Auth gate asks for `گذرواژه`
(masked field) → `POST /api/login` → session token kept in
`localStorage hamdars-key` and sent as Bearer; any 401 clears the
stored session and reopens the login form (no retry logic), 429 shows
«چند لحظه دیگر تلاش کن». 5s poll refreshes status +
pomo clock. Labels: تکلیف/گزارش کار/آمادگی آزمون/پروژه/سایر،
مهم/معمولی/کم‌اهمیت، لقمه کوچک/ویژه/اضطراری، تمرکز/استراحت
کوتاه/طولانی، شنبه..جمعه، کلاس/آزمایشگاه/حل تمرین. Compact
jalaali-js port formats dates; Persian-digit helper; HTML escaper.
(`tooling/webremote/playground.html` is the throwaway design-preview
mock — do not ship.)

### 6.4 Threat model (WebRemote)

Transport is **cleartext HTTP on the LAN** (no TLS by design — zero
dependencies, single phone + browser). Anyone on the same network can
sniff the address + Bearer token and replay it while the server runs;
on shared networks (dorm / university Wi-Fi) assume sniffing is
practical. `GET /api/backup` is a **full-data exfiltration point**: one
request downloads every table (tasks, courses, habits, chellehs, AI
history digests — everything except the API key, which is never in Room).

Mitigations (all enforced, not advisory): server runs only while the
user explicitly enables it (and only with a saved passphrase);
**auto-stop after 30 minutes without successful auth** (default ON,
monotonic clock, 401-probes cannot keep it alive); **memory-only
sessions** (every restart/stop/passphrase-change is a full reset —
there is nothing to remotely clear because nothing persists);
**login rate limiting** (5 consecutive fails → 60s global lockout, no
extension, even-correct-gets-429 inside); **per-install random salt +
SHA-256** (hash outside backups, timing-safe compare, fresh salt per
change); in-memory **401/429 counters** surfaced on the settings
screen; explicit red LAN warning («ترافیک مرورگر روی شبکه محلی
رمزنگاری نمی‌شود…» + «گذرواژه کوتاه + شبکه محلی یعنی فقط شبکه
خانگی»); `Cache-Control: no-store`, `Connection: close`, 64KB
header / 2MB body caps.

Residual risks: an attacker already on the LAN inside the exposure
window gets full read/write until auto-stop or manual stop; a **short
passphrase + LAN = home network only** (brute-forceable on-LAN —
mitigated by lockout + auto-stop + home-only guidance, not eliminated).
**Fail-closed store (P0).** The passphrase store answers with a *typed*
state, never a boolean: `Unset` (never configured) / `Available(salt,hash)` /
`Unreadable(error)`. Collapsing the last two into "no passphrase" is what once
made a keystore-backed store failure look like a lost passphrase, so an
unreadable store now **refuses to start the server** and surfaces the reason on
the settings screen, and `/api/login` answers **503 with no session** — never
401-as-wrong-passphrase, and never "no passphrase required". Read failures are
logged (class + message, never values). A successful write is verified by
read-back, so a dropped write cannot report itself as saved. Locked by
`WebRemoteFailClosedTest`.

There is deliberately no per-IP accounting — the app is single-user and
the only legitimate client is the owner.

## 7. Verification regime

Commands (offline-first; `--offline` mandatory): `./gradlew
:app:testDebugUnitTest :app:assembleDebug --offline` (JVM test count in `STATUS_FOR_REVIEW.md` §2),
`./gradlew :app:assembleRelease --offline` (R8), `./gradlew
:app:connectedDebugAndroidTest
-Pandroid.testInstrumentationRunnerArguments.class=….MigrationTest
--offline` (4 on-device; ALWAYS `tooling/pretest_backup.sh backup`
first — the run uninstalls the app), `python3 tooling/audit_strings.py` (exit 0).
Install `adb install -r …`, start MainActivity, scan
`adb logcat -d --pid=$(adb shell pidof -s com.hamdars.app)` for
`FATAL|AndroidRuntime` (must be 0). UI verification via
`uiautomator dump` + taps/swipes; webremote matrix via
`adb forward tcp:51216 tcp:51216` + login matrix (`POST /api/login`
ok / 401 / 5×fail → 429 + `retryAfterSec` / expiry unlock /
passphrase-change invalidates / auto-stop + 401/429 counters on screen)
with Bearer curl (never `adb reverse`
for this port — the server holds the device side itself); AI via
`/api/parse` or `AI_SELF_TEST`. Device grants (no taps):
`pm grant … POST_NOTIFICATIONS`,
`appops set … android:schedule_exact_alarm allow` (exact string —
`android:exact_alarm` is unknown on-device),
`dumpsys deviceidle whitelist +…`, `svc power stayon usb`, max
screen timeout. Keep USB charging; gate heavy work on rising battery.
Done-criteria per change: unit green + audit 0 + build(s) green +
install + 0 FATAL + touched surfaces re-verified on device + docs
(`TEST_REPORT.md` rows) + commit + push `master`.

## 7b. Open decisions needing human judgment

Engineering decisions that are *not* settled by evidence alone. Each needs an
owner's call; the living copy (with the unverified items) is
`STATUS_FOR_REVIEW.md` §3-§4, which `tooling/gen_status.sh` preserves across
regeneration.

1. **AGP 8.2.2 → 8.5.2 (B17 — DONE).** AGP 8.2.2 did not 16KB-align `.so` files in
   the APK: a dialog on 16KB-page devices and a Play submission blocker.
   Benign on the 4KB test device. The bump was taken on 2026-09-28 as
   **AGP 8.5.2 + Gradle wrapper 8.7** (Kotlin 1.9.22, KSP 1.9.22-1.0.17, Hilt 2.50
   and Room 2.6.1 all unchanged), verified with
   `tooling/check_16kb_alignment.py`. `targetSdk` was deliberately left at 34.
2. **Remote-AI consent + a stored API key.** The AI key store shares its
   mechanism with the WebRemote passphrase store, so "does the key survive a
   reboot" is very likely yes — but it is **unverified**, because storing a key
   requires the owner to accept «رضایت استفاده از راه دور», which sends
   sentences/dates/course names to a remote server. Privacy call, not technical.
3. **On-device model default.** q8 1.5B stays: on a 20-prompt Persian fixture it
   produced 18/20 valid JSON, the 0.5B q8 candidate produced 0/20 (it rambles
   prose). Cost: ~2.2GB resident. Revisit if the owner hits RAM pressure, or if
   an upstream q4 1.5B ever appears (none does — the community repo ships
   f32/q8 only, so the "smaller quant" idea in earlier notes is not currently
   available).
4. **`tooling/pretest_backup.sh` wipe detection.** `restore-if-wiped` detects a
   *missing* package/database only. A `connectedAndroidTest` run that leaves an
   **empty** database is reported as "no wipe detected" and restores nothing.
   Hardening it (row-count assertion) is cheap and not yet done — needs a go-ahead
   because it changes the safety script everyone relies on.
5. **WebRemote timing defaults.** 30-minute auto-stop and the 5→60s login
   lockout were chosen as conservative defaults with no usage data behind them.
6. **SOCKS5 proxy credentials (2026-09-27).** Android cannot authenticate a
   SOCKS5 proxy, so the settings UI refuses a username/password and says to use
   HTTP instead. A user whose only proxy is a password-protected SOCKS5 is
   genuinely stuck; supporting it would need a native SOCKS implementation or an
   OkHttp dependency, and the acceptable trade is the owner's call.
7. **The chat surface (2026-09-27).** B1/B2 are blocked on a reference mockup the
   owner agreed to produce, and the decision from that round stands: chat is
   REMOTE-only, because the proven on-device model measures 43.3 s per turn at
   2.07 GB resident and the 0.5B alternative produced 0/20 valid JSON, so the
   brief's "chat < 3s local" is physically unreachable. Voice input was dropped:
   zero foundation, and `SpeechRecognizer` streams audio to Google servers, which
   the consent dialog does not cover.

## 8. Gotcha ledger (fixed — do not regress)

- **B15**: `LOCKED_BOOT_COMPLETED` never fires without
  `directBootAware`; only `BOOT_COMPLETED`, alarms resume on unlock.
- **B17 (CLOSED 2026-09-28)**: AGP 8.2.2 didn't 16KB-align `.so` inside the APK.
  Resolved by the toolchain bump to **AGP 8.5.2 + Gradle wrapper 8.7**; verified
  `tooling/check_16kb_alignment.py` PASS on the release APK, and a fresh install
  on a 16KB-page device (SDK 36) shows no dialog. `targetSdk` deliberately stays
  34.
- **Migration SQL**: Room validates migrated tables exactly — plain PKs,
  no CHECK/DEFAULT text, or launch dies.
- **MediaPipe SIGABRT**: over-budget input kills the process
  uncatchably — budget floor + prompt fitter are load-bearing.
- **R8**: `tasks-genai` needs `-dontwarn com.google.auto.value.**`.
- **Kotlin KDoc**: `/*` inside doc comments nests — never write
  `/api/*` in KDoc.
- **Compose `weight`**: no import (resolves from RowScope receiver);
  `foundation.layout.weight` is internal.
- **KSP/Hilt**: `isLoadedFor`-style state must include every load
  parameter (file AND budget) or stale sessions survive.
- **`adb reverse` vs `forward`**: reverse binds the DEVICE port (fails
  when the app holds it — WebRemote); forward binds the HOST port.
- **Merge floor**: rule dueAt beats model dates, always.
- **Backup-before-destructive**: `tooling/pretest_backup.sh backup`
  before any connected-test phase (they uninstall the app — two wipes on
  record); `importJson` additionally writes its own internal safety copy,
  so restores are doubly covered.

*End of REBUILD.md — the live test count is in `STATUS_FOR_REVIEW.md` §2
(regenerated by `tooling/gen_status.sh`); 4 migration tests, 13 router tests,
audit, and the device matrices in §7 are the executable version of this
document.*



