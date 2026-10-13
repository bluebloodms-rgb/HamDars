# HamDars — FEATURE INVENTORY (Phase 0)

> What the product does **today**, documented without reference to the future
> Life OS vision. State vocabulary:
> **IMPLEMENTED** · **PARTIALLY_IMPLEMENTED** · **DEAD_CODE / UNUSED** ·
> **UNKNOWN**.
>
> "Test coverage" names the concrete test class(es), or says **NONE**.

---

## FEATURE-001 — Courses & class meetings
- **Description:** CRUD for university courses (name, professor, colour, credits,
  notes, importance/difficulty 1–5, volume in pages) and their weekly meetings
  (day 0=Saturday..6=Friday, minutes-from-midnight, location, type).
- **User value:** the academic spine of the app — everything else references a course.
- **Screens:** SCREEN-006, SCREEN-007
- **Entities:** `courses`, `sessions` (+ `tasks.courseId` as a plain Long with **no FK**)
- **Implementation:** `data/db/CourseEntities.kt`, `data/db/CourseDaos.kt`,
  `CoursesViewModel` (`CoursesScreen.kt:53`), `CourseDetailViewModel`
  (`CourseDetailScreen.kt:60`), `core/plan/CourseRules.kt`
- **State:** **IMPLEMENTED** — but **no service layer**; both ViewModels write
  DAOs directly, and `WebApi` does too.
- **Tests:** `core/plan/CourseRulesTest.kt` (3) covers only the 3-credit pair-mate
  rule. No tests for course CRUD or session CRUD. **Coverage: effectively NONE**
  for the CRUD path.
- **Known issues:** the 3-credit "paired course" auto-checkbox only applies to
  *new* sessions (`SessionFormDialog.kt:78`). `MoreScreen` surfaces courses under
  the section header «درس‌ها و برنامه».

---

## FEATURE-002 — Task & exam tracking
- **Description:** tasks with type (تکلیف/گزارش کار/آمادگی آزمون/آزمون/پروژه/سایر),
  linked course, ISO due date-time, priority, estimate, notes, status, createdAt,
  completedAt. Deadline countdown + urgency colouring.
- **User value:** the daily to-do spine.
- **Screens:** SCREEN-001, SCREEN-003, SCREEN-004
- **Entities:** `tasks`
- **Implementation:** `TaskService` (`createTask`, `createTasks`, `setStatus`,
  `updateTask`, `deleteTask`) — **the only entity with a real service**, plus
  `TaskReminderSink` seam.
- **State:** **IMPLEMENTED**
- **Tests:** `service/TaskBatchTest.kt` (8), `ui/kit/ham/DeadlineBucketTest.kt` (9),
  `ui/kit/ham` `CountdownBucketTest` (4), `core/format/CountdownTest.kt` (6),
  `ai/agent/AiActionExecutorTest.kt` (28).
- **Known issues:** swipe-to-complete is implemented but untested on device;
  `TodayViewModel` bypasses the service with `taskDao.update` (`TodayScreen.kt:462`).

---

## FEATURE-003 — Weekly timetable grid
- **Description:** Sat→Fri grid of class meetings with an hour axis, a live "now"
  line, and non-blocking overlap detection.
- **User value:** "where do I have to be".
- **Screens:** SCREEN-002
- **Entities:** `sessions`, `courses`
- **Implementation:** `ui/screens/timetable/TimetableScreen.kt:109`,
  `TimetableViewModel:69`, `detectOverlaps` (`:320`, exported and pure)
- **State:** **IMPLEMENTED**
- **Tests:** **NONE** for `detectOverlaps` or the grid.
- **Known issues:** no loading or error state. A **dead duplicate file**
  `ui/screens/TimetableScreen.kt` (24-line stub) still exists (BUG-006).

---

## FEATURE-004 — Jalali calendar month view
- **Description:** Jalali month grid (Persian month/year, Persian digits) with
  per-day markers and a day agenda listing sessions and tasks.
- **User value:** month-level awareness; exam dates at a glance.
- **Screens:** SCREEN-004
- **Entities:** `sessions`, `tasks` (read)
- **Implementation:** `ui/screens/calendar/CalendarScreen.kt:164`,
  `CalendarViewModel:92`, `monthCells(jy, jm)` (`:72`, pure)
- **State:** **IMPLEMENTED**
- **Tests:** `ui/screens/calendar/CalendarMonthTest.kt` (6) — covers the pure
  `monthCells` maths only.
- **Known issues:** `CalendarViewModel` holds navigation-ish selected state in
  the ViewModel as `mutableStateOf` (`:106-111`) rather than in the composable
  or `SavedStateHandle`.

---

## FEATURE-005 — Automatic daily / weekly study planner
- **Description:** places task-estimate chunks into free gaps between sessions
  and fixed blocks, honouring priority, 3-credit weight, course importance and
  difficulty, a max-2-consecutive-same-task rule, a booking-ratio budget, and a
  past-guard for today. `atRisk` flags a chunk that lands after its deadline.
- **User value:** turns "a list of deadlines" into "a schedule".
- **Screens:** SCREEN-001 (buttons «برنامه امروز» / «برنامه هفتگی»), plan chunks
  in the Today timeline
- **Entities:** `plan_chunks`, `tasks`, `sessions`, `fixed_blocks`, `courses`
- **Implementation:** `core/plan/AutoPlanner.kt` (234 lines, pure),
  `PlanService.kt` (`generateDaily`, `generateWeekly`, `generateFor`),
  `PlanDao.deleteAutoChunksBetween`
- **State:** **PARTIALLY_IMPLEMENTED — and defective.** It works, but it
  regenerates destructively and can schedule into the past.
- **Tests:** `core/plan/AutoPlannerTest.kt` (16), `AutoPlannerNowBoundTest.kt` (14),
  `CourseRulesTest.kt` (3). All pass.
- **Known issues — BUG-001 (HIGH, reproduced on device):**
  1. `generateWeekly()` builds the window from Saturday, so on 6 of 7 days the
     window includes already-past days (`PlanService.kt:48-53`).
  2. `AutoPlanner` applies its past-guard **only** when
     `dateIso == todayIso`; earlier dates fall to `else -> dayStart`
     (`AutoPlanner.kt:177-181`).
  3. Therefore the planner books work on days that have already passed, while
     `deleteAutoChunksBetween` (`PlanService.kt:111`) has already destroyed
     today's legitimate chunks.
  4. Observed: one tap replaced the at-risk chunk for 2026‑10‑06 with a block
     dated **2026‑10‑03**, and the UI reported success.
  5. `deleteAutoChunksBetween` excludes `pinned = 1`, so pinned chunks survive —
     this bounds the damage.

---

## FEATURE-006 — Fixed recurring blocks
- **Description:** recurring personal commitments (sleep, meals, prayer…) as
  `dayMask` + minute range; overnight ranges supported.
- **User value:** protects real-life time from being scheduled over.
- **Screens:** SCREEN-008
- **Entities:** `fixed_blocks`
- **Implementation:** `FixedBlocksViewModel:61` — **direct `FixedBlockDao` writes**,
  no service.
- **State:** **IMPLEMENTED**
- **Tests:** **NONE**
- **Known issues:** `WebApi` has no route for `fixed_blocks`, so this feature is
  invisible to the web UI.

---

## FEATURE-007 — Weekly habit check-offs
- **Description:** habits with `targetPerWeek`, one check per day, adherence %,
  weekly records.
- **User value:** light-weight recurring habits.
- **Screens:** SCREEN-001 (ring), SCREEN-009
- **Entities:** `habits`, `habit_checks`
- **Implementation:** `HabitDao`; `HabitsViewModel:60`; `TodayViewModel:362-363`
  writes `habit_checks` directly
- **State:** **IMPLEMENTED**
- **Tests:** `ai/agent/AiQueryExecutorTest.kt` (reads), `ai/provider/*` (indirect).
  No dedicated habit tests.
- **Known issues:** **no service**, and `WebApi` performs unchecked
  `habitDao.insertCheck/deleteCheck` (`WebApi.kt:493,496`) — BUG-014/RISK-005.

---

## FEATURE-008 — «چله» 40-day growth-habit engine
- **Description:** a growth habit with three bite sizes (لقمه کوچک / ویژه /
  اضطراری), 40-day chellehs, attempt counter, one bite per day (`UNIQUE(habitId,date)`),
  reset/fail semantics, an optional grace backfill, rollover evaluation, a
  failure-forgiveness mode, and an evening nudge.
- **User value:** the app's deepest habit mechanic and a genuine differentiator.
- **Screens:** SCREEN-009 (create/list), SCREEN-010 (6-step wizard), SCREEN-011 (detail + bite buttons)
- **Entities:** `growth_habits`, `chellehs`, `daily_bites` (+ `settings.chelleh*`)
- **Implementation:** `core/chelleh/ChellehEngine.kt` (pure),
  `ChellehService.kt` (createHabit, checkIn, uncheck, graceBackfill,
  `evaluateAll`, completeChelleh, failHabit), `ChellehSettingsStore` seam,
  `DefaultChellehSettingsStore`
- **State:** **IMPLEMENTED**
- **Tests:** `core/chelleh/ChellehEngineTest.kt` (17),
  `service/VocabServiceTest.kt` (20, covers the check-in side effect)
- **Known issues — BUG-005 (MEDIUM, observed on device):**
  `HamdarsApp.onCreate` runs `chellehService.evaluateAll()` on **every cold
  start** (`HamdarsApp.kt:48-50`). During this session it silently marked both
  of the owner's growth habits `FAILED` (`endDate = 2026-10-06`) and created
  attempt-2 replacements, purely because the app was opened. There is no
  user-visible notice and no undo. Whether the failure should be attributed to
  the actually-missed day rather than to "today" is **UNKNOWN** (the owner's
  `daily_bites` table is empty, so it is unclear when a day was actually missed).

---

## FEATURE-009 — Pomodoro timer & study log
- **Description:** work/short-break/long-break cycles with configurable
  durations, a foreground service, notifications, optional task binding,
  persistence of wall-clock `endAt` across process death, and a study-log row per
  completed work phase.
- **User value:** timed deep work plus the data that drives the weekly report.
- **Screens:** SCREEN-019; reachable from More and from a task detail
- **Entities:** `settings` (durations), `study_logs`
- **Implementation:** `core/pomodoro/PomodoroEngine.kt` (pure),
  `service/PomodoroController.kt` (an `object`, not injected),
  `PomodoroService.kt` (FGS `specialUse`), `PomodoroState.kt` (persisted in
  SharedPreferences `hamdars_pomodoro`), `PomodoroNotifications.kt`,
  `PomodoroStudyLogDiagnostics.kt`, `core/pomodoro/StudyLogGate.kt`
- **State:** **IMPLEMENTED** — and is the highest-risk area in the repo, per the
  two documented incidents in `AGENTS.md` where real pomodoro rows landed in the
  owner's real study log.
- **Tests:** `core/pomodoro/PomodoroEngineTest.kt` (4),
  `StudyLogGateTest.kt` (7)
- **Known issues / mitigations already in place:**
  - `StudyLogGate` suppresses study-log writes for a work phase that completes
    while the app is not in the foreground **in DEBUG builds only**, logging
    `HamDarsStudyLog: SUPPRESSED …`. Release behaviour is intentionally
    unchanged. Verified working on this device: the post-session
    `STUDYLOG_COUNT` broadcast reported `written=0 suppressed=0 armed=false
    foreground=true`.
  - `PomodoroScreen` calls the controller's static methods directly from the
    composable (`:151,162,169,175,181`), so the screen is untestable off-device.
  - `SystemClock.elapsedRealtime()` is used here as the single documented
    exception to the `AppClock` rule.

---

## FEATURE-010 — Spaced-repetition vocabulary (SM-2)
- **Description:** decks with optional course/habit links and daily new/review
  limits; cards with `ease`, `intervalDays`, `reps`, `lapses`, `dueEpochDay`,
  `suspended`; a queue builder capped by daily limits; grading that writes a
  review-log row for **every** answer including "Again" re-answers; leech
  detection; nightly study-log rows; session-end habit check-in; CSV
  import/export; a deliberately narrow 4-column projection (`VocabQueueRow`) so
  a 10 000-card deck does not hydrate 10 000 strings.
- **User value:** long-term retention of terminology; the newest and most
  polished module.
- **Screens:** SCREEN-021, SCREEN-022 (5 sheets), SCREEN-023; entry also from
  SCREEN-001 via a deck picker
- **Entities:** `vocab_decks`, `vocab_cards`, `vocab_review_logs`
- **Implementation:** `core/srs/{SrsScheduler,SrsQueue,Bidi,BulkParser,VocabCsv}.kt`
  (pure), `VocabService.kt` (511 lines), `VocabDao`, `SrsSettings`
- **State:** **IMPLEMENTED**
- **Tests:** `core/srs/{Sm2SchedulerTest(9), SrsQueueTest(8), BidiTest(4),
  BulkParserTest(9), VocabCsvTest(11)}` = 41 JVM tests; `VocabServiceTest.kt` (20);
  instrumented `VocabQueuePerfTest` (1), `VocabQueuePerf10kTest` (2, real
  file-backed SQLite), `VocabBackupTest` (2). **Best-covered feature in the app.**
- **Known issues:** `VocabDeckViewModel.Ui.loading` is written (`:118,129`) but
  never read by the screen, so the deck page has no loading state despite having
  the flag (BUG-008). Error messages render as plain `Text`, not error styling.

---

## FEATURE-011 — Weekly report
- **Description:** per-course minute bars, created/completed/missed counts,
  habit summary, for the current Jalali week; optional AI study advisor with a
  privacy toggle and a deterministic local fallback.
- **User value:** the retrospective loop.
- **Screens:** SCREEN-012
- **Entities:** `study_logs`, `tasks`, `habits`, `habit_checks`, `sessions` (all read)
- **Implementation:** `core/report/WeeklyReport.kt` (pure builder),
  `WeeklyReportViewModel:58`, `ai/advisor/StudyAdvisor.kt`
- **State:** **IMPLEMENTED**
- **Tests:** `core/report/WeeklyReportBuilderTest.kt` (3), `ai/advisor/StudyAdvisorTest.kt` (5)
- **Known issues:** `WebApi`'s `/api/report` duplicates this logic rather than
  reusing it (`WebApi.kt:595-628`) — two implementations of the same report.

---

## FEATURE-012 — JSON backup / restore
- **Description:** versioned JSON export of the user tables, a dry-run preview
  with per-table counts, replace-all import inside one transaction, a
  Keystore-free internal safety copy written before any import, and FileProvider
  sharing of the export.
- **User value:** the only data-protection mechanism the user has
  (`allowBackup="false"`).
- **Screens:** SCREEN-013; `BackupSafety` also guards WebRemote
- **Entities:** all 15 digest-tracked tables + the 5 `ai_*` tables
- **Implementation:** `service/BackupService.kt`, `service/BackupSafety.kt`
  (`CacheSafetyBackupStore`)
- **State:** **IMPLEMENTED** — and unusually well defended.
- **Tests:** `service/BackupSafetyTest.kt` (4), `GoldBackupShapeTest.kt` (6),
  instrumented `BackupCompatTest.kt` (4, imports v1–v4 fixtures)
- **Known issues — BUG-022 (MEDIUM):** `GoldBackupShapeTest`'s six tests guard
  with `if (!goldFile.exists()) return`. Because `recovery/backup/` is
  **git-ignored**, on any clone that is not this machine the tests report
  **green while asserting nothing** — and only one of the six even prints a
  skip notice.

---

## FEATURE-013 — Notifications, reminders and boot survival
- **Description:** seven notification channels (deadlines, classes, pomodoro,
  daily summary, chelleh, webremote, vocab); exact alarms for task deadlines,
  class reminders, a daily summary, the chelleh nudge and the nightly vocab
  reminder; re-scheduling on every app open and after `BOOT_COMPLETED`.
- **User value:** the app works without being opened.
- **Screens:** none (background)
- **Entities:** `settings` (lead minutes, offsets, reminder toggles, times)
- **Implementation:** `service/ReminderScheduler.kt` (+ `TaskReminderSink`
  interface bound in `di/AppModule.kt:80-82`),
  `receiver/ReminderReceiver.kt`, `receiver/BootReceiver.kt`,
  `HamdarsApp.createNotificationChannels()`
- **State:** **IMPLEMENTED**
- **Tests:** **NONE.** No test asserts that an alarm is scheduled, fires, or is
  cancelled. `TaskBatchTest` uses a `FakeScheduler`, which only proves the
  service calls the seam.
- **Known issues:** `BootReceiver` handles `BOOT_COMPLETED` only; `LOCKED_BOOT_COMPLETED`
  was deliberately dropped (documented at `AndroidManifest.xml:47-52`).
  Requires `SCHEDULE_EXACT_ALARM` + `USE_EXACT_ALARM`, and the settings screen
  has a battery-optimisation row with an `ON_RESUME` re-read.

---

## FEATURE-014 — Rule-based Persian natural-language quick add
- **Description:** parses a Persian sentence into a task draft **with no AI and
  no network**: Jalali month/day forms, relative days, weekday names, times,
  type keywords, priority keywords, Arabic yeh/kaf folding, Persian-digit
  normalisation, multi-intent clause splitting, and fuzzy course matching scored
  as course-name coverage with a 0.34 floor.
- **User value:** the single most-used AI-adjacent feature, and it works offline.
- **Screens:** SCREEN-003 (quick-add bar «تجزیه»)
- **Entities:** `tasks` (on confirm), `ai_history` (telemetry)
- **Implementation:** `ai/parse/QuickAddParser.kt`, `EnhancedPersianParser.kt`
  (612 lines), `AiAssistant.ruleBasedParse/ruleBasedParseAll`,
  `QuickAddViewModel`, `ui/screens/ai/QuickAddBar.kt`, `StackedDrafts.kt`
- **State:** **IMPLEMENTED**
- **Tests:** **75 tests** — `EnhancedPersianParserTest.kt` (45, the largest test
  file), `QuickAddParserTest.kt` (9), `QuickAddJalaliDateTest.kt` (5),
  `TaskDraftParserTest.kt` (12), `PromptTemplatesTest.kt` (4)
- **Known issues:** `EnhancedPersianParser` classifies `CREATE_HABIT` and
  `SCHEDULE_CHELLEH` intents (`ParsedIntent`, `:19-31`) but **no agent tool
  exists** for either — dead branches.

---

## FEATURE-015 — Optional AI: refinement, chat and a confirm-gated agent
- **Description:** three AI capabilities plus an agent.
  - `NL_TASK_PARSE` — refine a rule-based draft.
  - `CHAT` — a Persian "همیار" assistant, **remote providers only**.
  - `STUDY_ADVISOR` — 3–5 bullet study advice with a privacy toggle.
  - **Agent:** 9 tools (5 queries, 4 mutations) behind a **two-phase
    confirm** contract — `propose()` writes a `PENDING` `ai_suggestions` row and
    returns `RequiresConfirmation`; only `confirm()` mutates, gated on that row
    still being `PENDING` (exactly-once); `decline()` performs nothing.
- **User value:** optional convenience. The default mode is `NONE`; the app is
  fully usable with AI off.
- **Screens:** SCREEN-017, SCREEN-018; refinement also on SCREEN-003
- **Entities:** `ai_settings`, `ai_remote_config`, `ai_local_model`,
  `ai_history`, `ai_suggestions`
- **Implementation:** `ai/AiAssistant.kt`, `ai/chat/ChatViewModel.kt`,
  `ai/agent/{AiTool,AiActionExecutor,AiQueryExecutor,AiAgentExecutor,AiServices}.kt`,
  `ai/provider/{AiProvider,AiRouter,RemoteAiProvider,local/LocalAiProvider,ConnectionProbe}.kt`,
  `ai/prompt/PromptTemplates.kt`, `ai/safety/AiSafetyPolicy.kt`,
  `ai/http/CappedHttp.kt`, `ai/parse/{JsonLite,TaskDraftParser}.kt`
- **State:** **IMPLEMENTED** — with two wiring defects.
- **Tests:** **247 tests** across 20 files — the single most-tested area
  (agent 57, providers/HTTP/proxy 121, assistant/chat/history/safety 56,
  parsers/prompts counted under FEATURE-014).
- **Known issues:**
  - **BUG-009 (MEDIUM):** `ChatScreen` declares
    `onNavigate: (AiNavigationEffect) -> Unit = {}` (`:133`) and calls it at
    `:145`, but `HamdarsNavApp.kt:335-340` passes only `onBack` and
    `onOpenAiSettings`. The agent's «ویرایش» action therefore opens a
    task-form prefill that is **silently discarded**.
  - `AiNavigationEffect.OpenVocabReview` / `OpenPomodoro` are **never
    constructed** anywhere.
  - `AiQueryExecutor` caps answers at 12 rows by design.

---

## FEATURE-016 — On-device LLM (MediaPipe)
- **Description:** runs a `.task` Gemma/Qwen model through
  `com.google.mediapipe:tasks-genai:0.10.35` (the first 16 KB-aligned build),
  installed via the Storage Access Framework, stored in `filesDir/models/`,
  with a 1 GiB available-RAM gate before inference, a ≥ `sizeBytes + 200 MiB`
  free-space check, a 5-minute idle unload, and `onTrimMemory` unload.
- **User value:** private inference with no network.
- **Screens:** SCREEN-017 (local section)
- **Entities:** `ai_local_model`
- **Implementation:** `ai/provider/local/LocalAiProvider.kt` (+ `ModelFileStore`,
  `sha256Of`), `HamdarsApp.onTrimMemory:53-57`
- **State:** **PARTIALLY_IMPLEMENTED** — installed and `READY` on the owner's
  device (**`qwen15b.task`, 1 597 913 616 bytes ≈ 1.49 GB**), but chat is
  refused in local mode by design, and the integrity check is inert.
- **Tests:** `ai/provider/local/{TokenBudgetTest(5),LocalProviderGuardTest(4),ModelFileStoreTest(6)}`;
  instrumented `ModelBenchTest.kt` (1) — **not run in this phase**.
- **Known issues:**
  - **BUG-015 (MEDIUM):** `verifyAndInstall` only compares SHA-256 when
    `expectedSha256` is non-blank (`LocalAiProvider.kt:231`), and **both
    production callers pass `""`** (`AiSettingsViewModel.kt:406`,
    `AiSeedReceiver.kt:57`) — while the row is still written as `VERIFYING`
    (`:402`). A corrupt model is only caught at inference time.
  - `AiLocalModel.sourceUrl` (`AiEntities.kt:56`) has **no reader**.
  - The app's own perf claim in code is 43.3 s/turn at 2.07 GB resident
    (`ai/chat/ChatMessage.kt:69-73`) — a comment, not a measurement from this phase.

---

## FEATURE-017 — Remote AI provider + endpoint/proxy configuration
- **Description:** user-configured OpenAI-compatible HTTPS endpoint, API key,
  optional HTTP proxy with credentials, a connection probe, and a 1 MiB
  response cap with redirects **never** followed.
- **User value:** the only way chat works.
- **Screens:** SCREEN-017
- **Entities:** `ai_settings`, `ai_remote_config`
- **Implementation:** `ai/provider/RemoteAiProvider.kt`, `ai/http/CappedHttp.kt`,
  `ai/proxy/{ProxyConfig,EncryptedProxyStore,ProxyAuthenticator}.kt`,
  `ai/settings/{AiSettingsRepository,ApiKeyStore}.kt`, `ai/model/ModelFetcher.kt`
- **State:** **IMPLEMENTED.** Owner is configured for
  `https://opencode.ai/zen/v1`, model `nemotron-3-ultra-free`, 60 s timeout,
  512 max tokens, temperature 0.2, **`sendCourseNames = 1`**, consent version 2
  accepted.
- **Tests:** **121 tests** (providers/HTTP/proxy/model-fetching), including
  real-`ServerSocket` servers for `ModelFetcherTest` (18),
  `ConnectionProbeTest` (13), `RemoteRedirectTest` (5), `ProxyRoutingTest` (6).
- **Known issues:**
  - **BUG-017 (MEDIUM):** `AndroidManifest.xml:18-20` documents that cleartext
    exists so the user can point at an `http://` Ollama server on the LAN, but
    `res/xml/network_security_config.xml` permits cleartext **only** for
    `127.0.0.1` / `localhost` / `10.0.2.2`. A LAN `http://` endpoint **will
    fail**, and `RemoteAiProvider.isInsecureHttp()` (`:203`) has **no caller**,
    so the documented in-app warning does not exist either.
  - `ai_remote_config.retryMax` is documented but has **no reader** — there is
    no retry loop (BUG-019).
  - `ModelFetcher` never fetches a model *file*; it fetches the endpoint's
    model **name list** (BUG-020).
  - `CappedHttp.get` always reports elapsed = 0 for the models-GET path.
  - **No OkHttp/Retrofit** — deliberate, documented, and a consequence of the
    offline-cache constraint (`ModelFetcher.kt:43-46`).

---

## FEATURE-018 — WebRemote (control the app from a desktop browser)
- **Description:** a user-toggled embedded HTTP/1.1 server on port **51216**
  exposing a 22-route JSON API (status, today, tasks CRUD, courses CRUD,
  sessions CRUD, habits CRUD, habit check, chelleh check-in, pomodoro
  control, weekly report, plan generation, backup download, AI parse) plus a
  bundled single-file web UI, guarded by a passphrase with SHA-256+salt
  storage, 192-bit in-memory bearer tokens, a 5-failure/60-second global
  lockout, and a 30-minute authenticated-inactivity auto-stop.
- **User value:** the owner can read and act on their data from a laptop.
- **Screens:** SCREEN-016
- **Entities:** most tables (read + write), plus a Keystore store for the passphrase
- **Implementation:** `webremote/{WebServer,Router,WebApi,WebRemoteController,
  WebRemoteService,WebRemoteStore,WebRemoteAuth,WebRemotePolicy}.kt` +
  `assets/webremote/index.html` (45 KB)
- **State:** **IMPLEMENTED** — with a serious security posture problem.
- **Tests:** **49 tests** — `WebRemoteAuthTest.kt` (19), `RouterTest.kt` (13),
  `WebRemoteFailClosedTest.kt` (9), `WebRemotePolicyTest.kt` (8). The
  fail-closed paths are genuinely well covered (unreadable store ⇒ 503, never
  treated as "no passphrase").
- **Known issues — BUG-018 (HIGH):**
  - `WebServer.kt:38` does `ServerSocket(port)` with **no `InetAddress`**, so it
    binds the **wildcard address** — reachable by every peer on the LAN.
  - **No TLS and no `Host` header validation** ⇒ the bearer token, the
    passphrase and `GET /api/backup` (the entire database) travel in cleartext.
    `usesCleartextTraffic="true"` does not protect an inbound socket; the
    network security config governs outbound traffic only.
  - `DELETE /api/courses/{id}`, `/api/sessions/{id}`, `/api/habits/{id}` and
    `/api/habits/{id}/check` write **DAOs directly** with no service
    validation, no soft delete and **no undo** — a violation of the `AGENTS.md`
    invariant (BUG-014).
  - **CSRF is effectively mitigated** by the custom `Authorization` header plus
    zero CORS headers and a 405 on `OPTIONS` — but only as a side effect.
  - Bad bearer tokens are counted but **not throttled** (only `/api/login` is).
  - `WebServer` uses an **unbounded** `newCachedThreadPool`; cheap LAN-side
    resource exhaustion.
  - `webremote/WebRemotePolicy.kt:17` `TokenValidator` is **DEAD_CODE** —
    production wires `SessionValidator`.

---

## FEATURE-019 — Onboarding, coach marks and changelog
- **Description:** a 5-slide welcome carousel (first launch only), 7
  one-shot per-screen coach tours with Persian tips, a replay hub (Guide), and
  an update changelog sheet; the launch gate decides between carousel, changelog
  and none based on a DB-has-data probe.
- **User value:** discoverability.
- **Screens:** SCREEN-020 plus the non-route overlays DIALOG-020/021/022
- **Entities:** none (all flags in SharedPreferences `hamdars_onboarding`)
- **Implementation:** `data/onboarding/OnboardingStore.kt` (uses `commit()`,
  not `apply()`, for durability), `ui/onboarding/CoachGate.kt`
  (`LaunchGateDecider.decide`), `CoachTours`, `WhatsNew`, `GuideScreen`,
  `WelcomeCarousel`, `OnboardingSlides`, `SlideArtView`, `CoachMarksOverlay`
- **State:** **IMPLEMENTED**
- **Tests:** `ui/onboarding/OnboardingGateTest.kt` (6) — gate + tour-content
  rules, JVM-testable without Compose.
- **Known issues:** the gate renders a bare background-tinted `Box` for the one
  frame before the async DB probe resolves (`HamdarsNavApp.kt:129-132`) — a
  deliberate, documented mitigation for a launch flash. `CoachMarksOverlay`
  calls `onDone()` during composition when a screen has no tips
  (`CoachMarksOverlay.kt:44`).

---

## FEATURE-020 — Settings
- **Description:** day start/end, pomodoro durations, class-reminder lead,
  deadline reminder offsets (comma-separated hours), class reminders on/off,
  daily summary on/off, Persian digits on/off, semester start/end (Jalali
  pickers), Chelleh grace + nudge time, vocab nightly reminder time, battery
  optimisation guidance with an `ON_RESUME` re-read, and a one-tap
  "add vocab review block" action.
- **User value:** the app's behaviour is almost entirely configurable here.
- **Screens:** SCREEN-015 (+ DIALOG-012/014)
- **Entities:** `settings` (single row, `id = 1`)
- **Implementation:** `SettingsRepository.kt` (**the only repository in the app**),
  `SettingsVm:37`, `ui/screens/more/SettingsScreenBody.kt:39` (presentational,
  no VM), `ReminderScheduler.scheduleAll()` after save
- **State:** **IMPLEMENTED**
- **Tests:** **NONE** for `SettingsRepository` or the screen.
- **Known issues:** no loading state; save is fire-and-forget with a message
  string. The settings screen needs **5 separate `TimeRow` pickers**, each with
  its own dialog state, all in one composable file.

---

## FEATURE-021 — Persian digits, Jalali dates and RTL
- **Description:** `PersianDigits` conversion, `toLatinDigits()` before every
  user-input parse, a hand-written `JalaliDate` converter with Iranian
  day-of-week (`0 = Saturday … 6 = Friday`), a Jalali date picker that
  rejects impossible days, forced RTL via
  `LocalLayoutDirection provides LayoutDirection.Rtl`, and an audited Persian
  orthography (`audit_strings.py`).
- **User value:** the app simply *is* Persian.
- **Screens:** all
- **Implementation:** `core/format/PersianDigits.kt`, `core/time/JalaliDate.kt`,
  `core/time/AppClock.kt`, `ui/theme/Theme.kt:155`, DIALOG-014,
  `tooling/audit_strings.py`
- **State:** **IMPLEMENTED** — and the `AppClock` invariant **holds** (see
  `BASELINE.md` §2.3).
- **Tests:** `core/time/{JalaliDateTest(8),JalaliDateRangeTest(13)}`,
  `core/format/PersianDigitsTest.kt` (5), `ai/parse/QuickAddJalaliDateTest.kt` (5)
- **Known issues:** RTL bugs are **not detectable by any automated test** —
  the 2026‑09‑27 incident (a `CenterEnd` alignment landing on the physical left
  in a forced-RTL layout) passed visual inspection and was caught only by
  comparing against the mockup. `HamProgressRing` therefore mirrors its sweep
  explicitly (`HamProgressRing.kt:50,63`), because `Canvas` does not inherit
  layout direction.

---

## FEATURE-022 — Design gallery (debug only)
- **Description:** a component gallery rendering every `Ham*` kit component in
  both themes, reachable from More and as route `design-gallery`, guarded by
  `BuildConfig.DEBUG`.
- **User value:** the substitute for Compose UI tests / screenshot testing.
- **Screens:** SCREEN-024
- **Implementation:** `ui/kit/ham/HamGallery.kt:40`
- **State:** **IMPLEMENTED (debug-only)** — absent from release entirely.
- **Tests:** **NONE** (it is a development tool).
- **Known issues:** because it is the *only* place some kit components are
  rendered, the gallery and production have drifted (see BUG-007).

---

## FEATURE-023 — ADB debug harness
- **Description:** seven debug-only broadcast receivers that make time
  (`SET_FAKE_NOW`/`CLEAR_FAKE_NOW`), the pomodoro
  (`SET_POMO_DEBUG`/`CLEAR_POMO_DEBUG`/`STUDYLOG_COUNT`), backup restore,
  theme (`SET_THEME`), onboarding (`RESET_ONBOARDING`/`RESET_CHANGELOG`/
  `RESET_CAROUSEL`/`RESET_COACH`) and AI self-test/seeding controllable from
  the shell.
- **User value:** this is what makes the device-testable behaviour in
  `TEST_REPORT.md` re-runnable at all.
- **Implementation:** `app/src/debug/**` + `app/src/debug/AndroidManifest.xml`
- **State:** **IMPLEMENTED (debug-only)**
- **Tests:** it is the substitute for tests here.
- **Known issues:** all receivers are `android:exported="true"`, so on a
  **release**-signed-with-debug-key build the debug manifest is not merged —
  but a debug build on an untrusted device would expose them. Verified working
  on device this session.

---

## FEATURE-024 — SharedPreferences persistence outside Room
- **Description:** five plain `SharedPreferences` files —
  `hamdars_onboarding`, `hamdars_pomodoro`, `hamdars_pomodoro_debug`,
  `hamdars_debug_clock`, `hamdars_debug_theme` — plus three **Keystore-encrypted**
  files: `hamdars_ai_keys` (API key), `hamdars_ai_proxy` (proxy password),
  `hamdars_webremote` (passphrase salt+hash).
- **User value:** secrets stay out of the database and therefore out of every
  backup export.
- **Implementation:** `OnboardingStore.kt`, `PomodoroState.kt:16`,
  `PomodoroDebugOverrides.kt:17`, `AppClock.kt:40`, `Theme.kt:123`,
  `ApiKeyStore.kt:32-43`, `EncryptedProxyStore.kt:44-59`, `WebRemoteStore.kt:78-89`
- **State:** **IMPLEMENTED**
- **Tests:** `ai/proxy/ProxyAuthenticatorTest.kt` (11), `ai/proxy/ProxyConfigTest.kt` (18),
  `webremote/WebRemoteAuthTest.kt` (19) cover the encrypted stores.
- **Known issues:** **no DataStore** — `SharedPreferences` is used for
  everything, so writes are not transactional and there is no type safety.
  `ApiKeyStore` correctly migrates and then deletes a legacy plaintext
  `filesDir/ai_key.bin` and a hand-rolled `noBackupFilesDir/ai_key.enc`
  (`:71-88`).

---

## FEATURE-025 — Remote backup sharing
- **Description:** the export is written to a temp file and shared through a
  `FileProvider` (`${applicationId}.fileprovider`, `res/xml/file_paths`).
- **User value:** lets the user move a backup off the device — critical given
  `allowBackup="false"` and the git-ignored `recovery/backup/`.
- **Implementation:** `service/BackupService.exportJson`, `BackupScreen.kt:37`
  (`rememberLauncherForActivityResult`), manifest `provider`
- **State:** **IMPLEMENTED**
- **Tests:** **NONE**
- **Known issues:** none observed. This feature is currently the *only* durable
  path off the device (RISK-001).

---

## FEATURE-026 — A second on-device Activity host pattern (debug)
- **Description:** three preview activities that host a composable in the real
  theme without the Hilt graph, driven by `--es` intent extras.
- **User value:** lets a new composable be rendered on a real device before it
  ships.
- **Implementation:** `debug/{AiConfirmPreviewActivity,ChatPreviewActivity,AiProxyPreviewActivity}.kt`
- **State:** **IMPLEMENTED (debug-only)**
- **Tests:** **NONE**
- **Known issues:** they duplicate theme wiring, so a preview can pass while the
  real screen differs.

---

## Dead code / unused — consolidated

| Item | File:line | Status |
|---|---|---|
| `ui/screens/TimetableScreen.kt` (whole 24-line file) | — | **DEAD** — superseded by `ui/screens/timetable/TimetableScreen.kt`; the nav graph imports the latter (BUG-006) |
| `HamNavBar` / `HamNavItem` | `ui/kit/ham/HamNavBar.kt:34,:14` | **DEAD in production** — raw `NavigationBar` used instead, colours duplicated |
| `HamTimelineRow` | `ui/kit/ham/HamMargin.kt:92` | **DEAD** — 0 call sites |
| `HamTileMark` | `ui/kit/ham/HamMargin.kt:126` | **DEAD** — its own docstring claims a use that does not exist |
| `HamNumeralHero` (composable) | `ui/kit/ham/HamDeadline.kt:116` | **DEAD** — name shadowed by a `TextStyle` of the same name in `ui/theme/Type.kt:92` |
| `SmallCard` | `ui/screens/today/TodayChrome.kt:393` | **DEAD** — 0 call sites |
| `TimelineBar` | `ui/screens/EmptyState.kt:60` | **DEAD** — 0 call sites |
| `ProxySection` | `ui/screens/ai/AiSettingsSections.kt:55` | **DEAD** — superseded by `ProxySubScreen` |
| `AiActionConfirmation` (2 overloads) | `ui/screens/ai/AiActionConfirmation.kt:80,:186` | **DEAD in production** — only the debug preview + a unit test |
| `TokenValidator` | `webremote/WebRemotePolicy.kt:17` | **DEAD** — production wires `SessionValidator` |
| `AiNavigationEffect.OpenVocabReview` / `.OpenPomodoro` | `ai/agent/AiNavigationEffect.kt:13-22` | **DEAD** — never constructed |
| `ParsedIntent.CREATE_HABIT` / `SCHEDULE_CHELLEH` | `ai/parse/EnhancedPersianParser.kt:19-31` | **DEAD branches** — classified but no tool exists |
| `ChellehWizardViewModel.savedId` | `ChellehWizardScreen.kt:66` | **DEAD** — written, never read |
| `TasksViewModel.createdIds` | `ai/QuickAddViewModel.kt:77` | **DEAD** — populated `:235`, never read |
| `AiHistoryRepository.clearAll()` | `ai/history/AiHistoryRepository.kt` | **DEAD** — 0 production callers |
| `ai_remote_config.retryMax` | `ai/data/AiEntities.kt:37` | **DEAD field** — no reader, no retry loop |
| `AiLocalModel.sourceUrl` | `ai/data/AiEntities.kt:56` | **DEAD field** — no reader |
| `RemoteAiProvider.isInsecureHttp()` | `ai/provider/RemoteAiProvider.kt:203` | **DEAD** — no caller, so the documented http warning never shows |
| `VocabDeckViewModel.Ui.loading` | `VocabDeckScreen.kt:108` | **DEAD field** — set `:118,:129`, never read (BUG-008) |
| `FormSheet` → `HamSheet` migration | `ui/kit/FormKit.kt:46` vs `ui/kit/ham/HamSheet.kt:32` | **PARTIALLY_IMPLEMENTED** — the comment says "migrates screen by screen" but 4 live `FormSheet` sites remain |

## UNKNOWN

- Whether any of the 15 **instrumented** tests currently passes (not run —
  `connectedAndroidTest` uninstalls the app and `AGENTS.md` bars it).
- Whether the configured remote AI endpoint is reachable and working today
  (no request was issued; doing so would spend the owner's tokens and send
  course names off-device).
- Real crash/ANR history for the owner — `BUG_REPORT.md` exists but was not
  audited as evidence in this phase.
- Accessibility conformance and TalkBack behaviour — no tooling was run.
- Performance characteristics of any kind — nothing was profiled.
