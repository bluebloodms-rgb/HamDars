# HamDars — PHASE 0 BASELINE

> **Scope of this document.** Phase 0 of the phase-gated transformation from a
> study app into a unified Personal Life OS. This is **information gathering
> only**. No production code was modified, no behaviour was changed, no bug was
> fixed. Everything below is either cited to repository evidence or marked
> UNKNOWN.
>
> **Baseline captured:** 2026-10-06, on commit `2223ecf` (branch `master`).
> **Method:** static inspection + the repository's own documented build/test
> commands + a read-only runtime smoke test on the owner's physical device
> (Samsung SM‑A546E, Android 16 / API 36). Exact commands and their real output
> are recorded in §1 and in `BASELINE_SUMMARY.json`.

---

## STEP 1 — Repository reconnaissance

### 1.1 Root structure

Single-module Gradle project. There is **no** multi-module split, no version
catalog (`gradle/libs.versions.toml` absent), no build-logic included build, and
no CI configuration directory in the repository.

```
/                      build.gradle.kts (plugin versions only)
                       settings.gradle.kts (include(":app"))
                       gradle.properties, gradlew, gradle/wrapper (Gradle 8.7)
                       local.properties (sdk.dir — gitignored)
  app/                 the only module
  docs/                TODO.md, AI_HANDOFF.md, design/, specs/, owner-notes/
  tooling/             repo self-verification scripts + bundled JDK 17
  test-evidence/       screenshots + JSON fixtures (incl. fixtures/ used by androidTest)
  recovery/            owner's real-data backups (GITIGNORED — may be the only copy)
  *.md at root         README, REBUILD (canonical spec), DESIGN_*, BUG_REPORT,
                       TEST_REPORT, STATUS_FOR_REVIEW, INTEGRATION_REPORT,
                       RECOVERY_REPORT, HANDOFF, report.md
```

`settings.gradle.kts:34` — `include(":app")`. **Module count = 1.**

### 1.2 Source sets

`app/src/{main,test,androidTest,debug}` — all four present, no `testFixtures`.

| Source set | `.kt` files | Role |
|---|---|---|
| `main` | 165 (≈29 148 LOC) | production |
| `debug` | 10 `.kt` + manifest | debug-only broadcast receivers, preview activities, fake clock |
| `test` | 65 `.kt` (+1 JSON resource) | JVM unit tests |
| `androidTest` | 6 `.kt` | instrumented / migration / perf tests |

### 1.3 Build system and toolchain

| Item | Value | Evidence |
|---|---|---|
| Gradle | **8.7** (`-bin`) | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | **8.5.2** | `build.gradle.kts:3` |
| Kotlin | **1.9.22** | `build.gradle.kts:4` |
| KSP | **1.9.22‑1.0.17** | `build.gradle.kts:6` |
| JDK required | **17** | `gradle.properties:1-8` comment; system `java` is 11 → **a JDK 17 must be supplied** |
| JDK used for this baseline | Temurin **17.0.20.1+1**, bundled at `tooling/jdk-17.0.20.1+1` | verified `java -version` |
| `compileSdk` / `targetSdk` | **34** / **34** | `app/build.gradle.kts:16,21` |
| `minSdk` | **26** | `app/build.gradle.kts:20` |
| `versionCode` / `versionName` | **1** / **1.0** | `app/build.gradle.kts:22-23` |
| Java/Kotlin target | 17 | `app/build.gradle.kts:47-52` |
| ABI filters | `arm64-v8a` only | `app/build.gradle.kts:28-30` |
| Compose compiler ext | **1.5.8** | `app/build.gradle.kts:70` |
| BuildConfig | enabled | `app/build.gradle.kts:56` |
| Release minify | R8 **on**, `proguard-android-optimize.txt` | `app/build.gradle.kts:38-39` |
| Release signing | **debug key** (documented as not-for-distribution) | `app/build.gradle.kts:37` |
| Room schema export | `ksp { room.schemaLocation = "$projectDir/schemas" }` | `app/build.gradle.kts:9-11` |

**Toolchain note (a real reproducibility hazard).** `gradle.properties` no longer
hard-codes `org.gradle.java.home` (commit `ae3c499` removed it), so a build now
requires `JAVA_HOME` to point at a JDK 17. The machine's default `java` is **11**,
which AGP 8.5.2 refuses. The only JDK 17 present is the one bundled inside
`tooling/`, and `tooling/jdk-*` is **git-ignored** — so a *fresh clone* has no
JDK 17 and therefore **cannot build at all** until the owner installs one. This
is recorded as RISK-009.

### 1.4 Android SDK actually present

`/home/mohammad/android-sdk`: `platforms/android-34`, `build-tools/34.0.0`,
`platform-tools`, `licenses`. **No `emulator/`, no `cmdline-tools/`, no
`system-images/`** → no AVD can be created in this environment, so only a
physical device can be used for runtime verification.

### 1.5 Repository resolution is mirror-based, offline-capable

`settings.gradle.kts` does **not** use `google()`/`mavenCentral()` directly. It
uses Chinese mirrors (`maven.aliyun.com`, `mirrors.cloud.tencent.com`) because
`dl.google.com` is unreachable here, plus a `resolutionStrategy.eachPlugin` hack
that rewrites the KSP plugin id to its real artifact coordinates because the
plugin marker POM is missing from the mirrors (`:16-18`). `dependencyResolutionManagement`
sets `FAIL_ON_PROJECT_REPOS`. Consequence: **builds work `--offline` once the
Gradle cache is warm**; a genuinely fresh clone must reach those mirrors.

### 1.6 Dependencies and what each is actually used for

Compose / UI
- `androidx.compose:compose-bom:2024.02.01` (BOM) → pins all Compose artifacts.
- `androidx.compose.ui:ui`, `ui-tooling-preview` → UI + `@Preview`.
- `androidx.compose.material3:material3` → Material 3 components, `ColorScheme`.
- `androidx.compose.material:material-icons-extended` → the icon set.
- `debugImplementation ui-tooling` → debug-only Compose tooling.

Core / lifecycle
- `androidx.core:core-ktx:1.12.0` → AndroidX extensions.
- `lifecycle-runtime-ktx / -compose / -viewmodel-compose : 2.7.0` → lifecycle
  scopes, `collectAsStateWithLifecycle`, `viewModel()`.
- `androidx.activity:activity-compose:1.8.2` → `ComponentActivity`, `setContent`, `enableEdgeToEdge`.
- `androidx.navigation:navigation-compose:2.7.7` → the single `NavHost`.

Persistence
- `androidx.room:room-runtime / room-ktx : 2.6.1` + `ksp room-compiler` → the
  only structured store; 20 entities, version 6.
- `androidx.security:security-crypto:1.1.0-alpha06` → `EncryptedSharedPreferences`
  for the AI API key, the HTTP-proxy password and the WebRemote passphrase.
- No DataStore anywhere — all preferences are plain `SharedPreferences`.

Dependency injection
- `com.google.dagger:hilt-android:2.50` + `hilt-android-compiler` (KSP) → the DI graph.
- `androidx.hilt:hilt-navigation-compose:1.1.0` → `hiltViewModel()`.

Concurrency / JSON / networking
- `kotlinx-coroutines-android:1.7.3` → all async work; `kotlinx-coroutines-test`
  in tests.
- `com.google.code.gson:gson:2.10.1` → backup export/import JSON and the
  remote-AI HTTP body.
- **No OkHttp, no Retrofit, no kotlinx-serialization** — verified by grep over
  every `*.gradle.kts` and `src/main`. Remote AI uses the platform
  `java.net.HttpURLConnection` on purpose (`ai/model/ModelFetcher.kt:43-46`:
  neither library was in the offline cache).

On-device inference
- `com.google.mediapipe:tasks-genai:0.10.35` → `LlmInference` on-device LLM.

Scheduling — **deliberately absent**
- **WorkManager is intentionally NOT used.** `app/build.gradle.kts:118-121`
  documents that all scheduling goes through `AlarmManager` +
  broadcast receivers (`ReminderScheduler` / `BootReceiver`) so the app stays
  offline and avoids an `InitializationProvider` on every cold start.

Image loading — **none**
- No Coil, Glide, Picasso or any image library. The app loads no remote or
  local raster images; all artwork is `Canvas`-drawn (see `HamEmptyState`,
  `SlideArtView`) and the one bundled web UI uses its own CSS.

### 1.7 Manifest, permissions, components

`app/src/main/AndroidManifest.xml`:
- Permissions: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`,
  `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, `WAKE_LOCK`, `FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_SPECIAL_USE`, `INTERNET`.
- `android:allowBackup="false"`, `usesCleartextTraffic="true"`,
  `supportsRtl="true"`, `networkSecurityConfig=@xml/network_security_config`.
- Components: 1 activity (`MainActivity`, the only launcher),
  2 receivers (`BootReceiver`, `ReminderReceiver`), 2 foreground services
  (`PomodoroService`, `WebRemoteService`, both `specialUse`), 1 `FileProvider`.
- **No deep links, no `intent-filter` other than MAIN/LAUNCHER, no
  `android:launchMode`, no `screenOrientation` lock.**

`app/src/debug/AndroidManifest.xml` adds **7 broadcast receivers** and
**3 preview activities**, all debug-only (never merged into release):
`FakeClockReceiver`, `PomodoroDebugReceiver`, `BackupDebugReceiver`,
`ThemeDebugReceiver`, `OnboardingDebugReceiver`, `AiSelfTestReceiver`,
`AiSeedReceiver`; `AiConfirmPreviewActivity`, `ChatPreviewActivity`,
`AiProxyPreviewActivity`.
This is a deliberate and well-built ADB-driven test harness — it is how
time, backup, theme and onboarding behaviour can be exercised without a UI
automation framework.

### 1.8 Static analysis and formatting

| Tool | Status |
|---|---|
| `tooling/audit_strings.py` | **present, tracked, exit 0.** A custom Persian/Arabic orthography + terminology linter over `app/src/main`, `app/src/debug`. |
| `tooling/verify.sh` | **present, tracked, PASS.** The pre-push gate. |
| `tooling/gen_status.sh` | regenerates `STATUS_FOR_REVIEW.md` (§1/§2/§5 computed, §3/§4/§6 preserved). Has a `--self-check`. |
| `tooling/check_16kb_alignment.py` | verifies 16 KB-page alignment of `.so` data offsets. |
| `tooling/pretest_backup.sh` | backup/restore guard with a 15-table **row-count digest**; has a device-free `selftest`. |
| `tooling/fontscale_sweep.py` | measures interactive-control heights at `fontScale` 130 %. |
| `tooling/render_mockups.py` | renders the design mockups to PNG. |
| Android Lint | **NOT RUNNABLE OFFLINE** — `:app:lintDebug` fails with `No cached version of com.android.tools.lint:lint-gradle:31.5.2`. `app/build.gradle.kts:58-62` disables `checkReleaseBuilds` for the same reason. → lint status is **UNAVAILABLE**, not "clean". |
| ktlint / detekt / ktfmt | **ABSENT** — no static Kotlin style or complexity tooling in the repo. |
| Formatter check | **ABSENT.** |
| CI | **ABSENT** — no `.github/`, no CI config; the gates are run manually via `tooling/verify.sh`. |

---

## STEP 2 — Architecture discovery

### 2.1 The architecture is *not* Clean/MVVM-by-the-book — it is a pragmatic single-module layered app

Reading the actual packages, the app is a **single-module, four-layer, DI-wired
Android app** that *approximates* MVVM but deviates from it in several
documented and undocumented ways. The deviations are the most important finding
of this step, so they are called out rather than smoothed over.

### 2.2 Layer map (evidence-based)

```
┌──────────────────────────────────────────────────────────────────────────┐
│ PRESENTATION  — package com.hamdars.app.ui                              │
│  • 24 navigation destinations, ONE flat NavHost (ui/HamdarsNavApp.kt)    │
│  • 25 @HiltViewModel classes (see §2.5)                                  │
│  • ui/theme/          Theme, Type, Shape, DesignTokens, Motion           │
│  • ui/kit/FormKit     FormSheet, SectionLabel, InlineError, ChipSelect…  │
│  • ui/kit/ham/        16-component design kit (Ham* prefixed)            │
│  • ui/onboarding/     carousel, coach marks, guide, What's-New          │
│  • ui/screens/**      one package per feature area                      │
├──────────────────────────────────────────────────────────────────────────┤
│ APPLICATION / SERVICE LAYER — package com.hamdars.app.service            │
│  TaskService, PlanService, ChellehService, VocabService, BackupService   │
│  ReminderScheduler (+ TaskReminderSink seam), BackupSafety               │
│  PomodoroController/Service/State/Notifications/DebugOverrides           │
│  ← this layer holds THE VALIDATION RULES (per AGENTS.md invariant)       │
├──────────────────────────────────────────────────────────────────────────┤
│ DOMAIN / PURE LOGIC — packages com.hamdars.app.core.*                   │
│  core/time      AppClock + JalaliDate (Jalali conversion, day math)      │
│  core/plan      AutoPlanner, CourseRules                                  │
│  core/chelleh   ChellehEngine                                            │
│  core/srs       SrsScheduler (SM-2), SrsQueue, Bidi, BulkParser, VocabCsv│
│  core/report    WeeklyReport builder                                     │
│  core/format    PersianDigits, Countdown, Motion(system-scale mapping)   │
│  core/model     Enums                                                    │
│  core/pomodoro  PomodoroEngine, StudyLogGate (debug suppression guard)    │
│  → genuinely pure, unit-tested with injected time (no Android deps)      │
├──────────────────────────────────────────────────────────────────────────┤
│ DATA LAYER — packages com.hamdars.app.data.*                             │
│  data/db/*      5 entity files, 3 DAO files, HamdarsDatabase (v6),      │
│                 Migrations.kt (5 migrations)                             │
│  data/repo      SettingsRepository (the ONLY repository)                  │
│  data/onboarding OnboardingStore                                         │
│  ─ plus two ADJACENT layers that are NOT under data/:                    │
│  ai/            33 files — its own entities, DAO, repositories,          │
│                 providers, HTTP, proxy, safety, settings                 │
│  webremote/      8 files — embedded HTTP server + REST API + its own     │
│                 auth and persistence                                     │
└──────────────────────────────────────────────────────────────────────────┘
```

### 2.3 What is genuinely good

- **The domain layer is real and genuinely pure.** `AutoPlanner.plan(...)`,
  `ChellehEngine`, `SrsScheduler`, `JalaliDate` and `WeeklyReport` take time
  as a *parameter* and have no Android imports. That is why 629 JVM tests can
  cover them without Robolectric.
- **The `AppClock` abstraction is enforced in practice.** A grep for
  `LocalDateTime.now() / System.currentTimeMillis() / LocalDate.now() /
  LocalTime.now() / Calendar.getInstance()` across all of `src/main` returns
  exactly **one** hit — `core/time/AppClock.kt:36`, i.e. inside the clock
  itself. The single documented exception is `SystemClock.elapsedRealtime()`
  for monotonic timer math. **The invariant HOLDS.**
- **Validation really does live in services.** `TaskService.createTask` refuses
  a blank title and a due date in the past; `VocabService` guards
  deck/card invariants; `ChellehService` owns the 40-day rollover rules.
- **Foreign keys and indices are declared properly**, and Room's
  `TableInfo` validation is exercised on-device by `MigrationTest`.
- **Migrations are non-destructive and gapless**: 6 exported schemas, 5
  migrations, 5 `MigrationTest` cases with `validate = true`.
- **Secrets are genuinely encrypted at rest** via Keystore-backed
  `EncryptedSharedPreferences`, and none of them is in the Room DB (hence
  outside every backup export).
- **The debug build has a real ADB-driven harness** (fake clock, onboarding
  reset, theme override, study-log gate) — unusual and valuable.

### 2.4 Where the architecture is inconsistent (documented, not smoothed over)

**(A) There is no repository layer.** Only `SettingsRepository` exists. Every
other screen reads and writes **DAOs directly**. Evidence — direct DAO writes
from ViewModels:

| Table | Written directly by | Evidence |
|---|---|---|
| `courses` | `CoursesViewModel` | `ui/screens/courses/CoursesScreen.kt:69-71` |
| `courses`, `sessions` | `CourseDetailViewModel` | `ui/screens/courses/CourseDetailScreen.kt:120,130-171` |
| `sessions` | `TimetableViewModel` | `ui/screens/timetable/TimetableScreen.kt:99` |
| `fixed_blocks` | `FixedBlocksViewModel` | `ui/screens/more/FixedBlocksScreen.kt:68,71` |
| `habits`, `growth_habits` | `HabitsViewModel` | `ui/screens/more/HabitsScreen.kt:105,108,111` |
| `habit_checks` | `TodayViewModel` | `ui/screens/TodayScreen.kt:362-363` |
| `tasks` | `TodayViewModel` | `ui/screens/TodayScreen.kt:462` |

Consequence: **there is no `CourseService`, `SessionService` or
`HabitService`.** Any business rule about a course, a class meeting or a weekly
habit has nowhere to live except a ViewModel or the HTTP layer — and that is
exactly what happened (see (D)).

**(B) The "AI/WebRemote never write DAOs directly" invariant in `AGENTS.md` is
FALSE.** `AGENTS.md` asserts AI/WebRemote go through services. Verified:
- AI writes: **HOLDS.** `ai/agent/AiActionExecutor` writes user tables only
  through the `TaskWriter` / `HabitChecker` seams (`ai/agent/AiServices.kt:25-38`,
  bound in `ai/di/AiModule.kt:75-79`). It *reads* `TaskDao`/`CourseDao` to
  resolve references, which is intentional and documented
  (`ai/agent/AiActionExecutor.kt:36-38`).
- WebRemote writes: **VIOLATED at 9 sites** in `webremote/WebApi.kt` —
  `courseDao.insert/update/delete` (`:373,396,402`),
  `sessionDao.insert/delete` (`:430,446`),
  `habitDao.insert/update/delete/insertCheck/deleteCheck` (`:468,477,484,493,496`).
  Those three DAOs have no service, so the layer that "must not" touch them is
  the only consumer. Recorded as BUG-014 (documentation) and RISK-005.

**(C) Presentation-layer code reaches past the ViewModel.** Three distinct
violations of the otherwise-consistent pattern:
- `ui/screens/pomodoro/PomodoroScreen.kt:151,162,169,175,181` calls
  `PomodoroService.start/pause/resume/skip/reset(context, …)` as **static
  object methods straight from a composable**, bypassing both the ViewModel and
  DI. `PomodoroScreen` is also the only screen that obtains its ViewModel
  *inside* the composable body rather than as a default parameter (`:76`).
- `ui/screens/tasks/TaskDetailDialog.kt:43-44` observes the
  `PomodoroState` singleton directly inside a dialog composable.
- `ui/HamdarsNavApp.kt:105,123` reads `GateViewModel.store` (a plain
  `OnboardingStore`) directly from the composable, bypassing the ViewModel.

**(D) The service layer is incomplete relative to the data layer.** 20 tables
but only 5 services. The tables with no service (`courses`, `sessions`,
`fixed_blocks`, `habits`, `habit_checks`) are exactly the ones with the most
mutation paths.

**(E) `ai/` and `webremote/` are full vertical stacks that sit outside the
layering.** Each has its own entities, DAO, repository, HTTP layer and settings
store, and `ai/` deliberately declares its service-facing interfaces itself
(`ai/agent/AiServices.kt:41-48`) so that `service/` never imports `ai/`. This
is a defensible boundary decision, but it means the app really contains
**three** partially-overlapping architectures (`app`, `ai`, `webremote`), not one.

**(F) There is no feature-module boundary.** Every feature's presentation,
ViewModel and any DAO access live in `app/src/main`. `TodayScreen.kt` alone is
1 331 lines and mixes a ViewModel, a 700-line timeline, 5 dialogs and helpers.

### 2.5 State ownership

- **25 `@HiltViewModel` classes**, all constructor-injected by Hilt, all
  resolved with `hiltViewModel()`. Every one of the 24 destinations except
  `about`, `guide` and `design-gallery` has one.
- State is exposed as `StateFlow`/`MutableStateFlow` and collected with
  `collectAsState` or `collectAsStateWithLifecycle`.
- **Forms are not in ViewModels.** `TaskFormDialog` (13 local states),
  `CourseFormDialog` (10), `SessionFormDialog` (7), `ChellehWizardScreen`
  (13 `remember`s), `BackupVm`, `AiSettingsViewModel` (13 `mutableStateOf`
  fields) hold form state in `remember`. Consequence: **a form is lost on
  configuration change and on process death** — there is no
  `SavedStateHandle` for form input anywhere except the two screens that take
  an id argument.
- `SavedStateHandle` is used in exactly two ViewModels —
  `CourseDetailViewModel` and `ChellehDetailViewModel` — and only to read the
  navigation argument.

---

## STEP 14 — Executive summary

### Current Application

HamDars today is a **single-user, offline-first Persian (RTL) Android planner
for a university student**. It is organised around one academic term: courses
and their weekly class meetings, assignments and exams with deadlines, a
weekly timetable, a generated daily/weekly study plan, a Pomodoro timer with a
study log, two different habit systems, a spaced-repetition vocabulary module,
a weekly report, JSON backup/restore, an optional AI assistant (on-device
MediaPipe or a user-configured remote OpenAI-compatible endpoint) and a
local-network web interface that lets the owner drive the app from a desktop
browser. It has an onboarding carousel, per-tab coach marks and an
update changelog. The UI language is Persian only; the layout direction is
**forced RTL** regardless of system locale.

It is a mature, unusually well-disciplined single-purpose app — not a
prototype — and its discipline is concentrated in the domain layer, the
migration story, the secret handling and the test harness.

### Technical State

- **Build:** green. `./gradlew :app:testDebugUnitTest :app:assembleDebug --offline`
  and `./gradlew :app:assembleRelease --offline` both **BUILD SUCCESSFUL**;
  debug APK 47.1 MB, release APK 29.4 MB; R8 completes; the release APK's
  one native library is 16 KB-page aligned.
- **Tests:** 629 JVM tests, **0 failures, 0 errors, 0 skipped**, verified by a
  forced `--rerun-tasks` run (the recorded XML totals and the run timestamps
  match). `tooling/verify.sh` **PASS**.
- **Lint:** **UNAVAILABLE** — Android Lint cannot resolve `lint-gradle` offline,
  so no Android Lint result exists for this baseline. Custom string audit
  exits 0.
- **Architecture:** layered but **not** MVVM/Clean. One flat `NavHost`, no
  repository layer except for settings, no services for 5 of the 20 tables,
  three overlapping vertical stacks, and presentation-layer code that calls
  service statics directly.
- **Data:** Room v6, 20 entities, 5 migrations, gapless and non-destructive,
  exported schemas 1–6 all tracked, 5 device-verified migration tests. Three
  separate Keystore-encrypted preference files hold all secrets, and none is
  inside the database.
- **Toolchain fragility:** a fresh clone has **no JDK 17** (the bundled one is
  git-ignored) and the default system JDK is 11, which AGP 8.5.2 rejects.

### Functional State

Mature and broad within its study niche: course/session/timetable management,
task and exam tracking with a countdown and urgency ramp, an auto-planner,
Pomodoro with persistence across process death, two habit systems
(weekly-check habits and 40-day «چله» growth habits with a rollover engine), an
SM-2 vocabulary module with decks/bulk CSV import/export and review logging, a
weekly report with an optional AI study advisor, JSON backup/restore with a
dry-run preview, a full-screen course/AI/chat/settings surface set, an
onboarding + coach-mark system, and the two AI surfaces (rule-based Persian
parsing that works with AI **off**, and optional AI refinement/chat/agent).

Also present and functional but secondary: the **WebRemote** embedded HTTP
server (8 file, 22 routes), and the on-device LLM provider.

### UI State

A coherent, documented design system exists: the «حاشیه‌نویس» («margin
notes») paper-and-ink direction — warm paper background, green study marks,
restrained terracotta for urgency — with two full M3 colour schemes, a
tokenised spacing/radius/type/elevation scale, a semantic urgency ramp
(`HamUrgency`) that never uses colour alone, a shared motion vocabulary, a
16-component `ui/kit/ham/` design kit, and `Canvas`-drawn empty-state artwork.
Dark mode, forced RTL, Persian digits and Jalali dates are handled
system-wide, and a `TokenContrastTest` locks WCAG contrast choices.

The inconsistencies are equally real and are all evidence-backed:
- **Two competing motion token systems** (`ui/theme/Motion.kt` → `HamMotion`
  vs `core/format/Motion.kt` → `Motion`) that **disagree on values** —
  standard duration 180 ms vs 240 ms, emphasized 300 ms vs 320 ms, spring
  damping 0.78 vs 0.85, stiffness 520 vs 380 — plus 35 raw
  `tween(`/`spring(` literals that bypass tokens entirely.
- **Four different bottom-sheet mechanisms** coexist: `FormKit.FormSheet`,
  `HamSheet`, a bare `ModalBottomSheet` (`WhatsNewSheet`) and plain
  `AlertDialog`, with an acknowledged-in-comment but **unfinished** migration.
- **The shared `HamNavBar` is unused in production**; the app uses a raw M3
  `NavigationBar` with copy-pasted colours.
- **Nine exported design-system components have zero production call sites**
  (`HamNavBar`, `HamTimelineRow`, `HamTileMark`, the `HamNumeralHero`
  composable, `SmallCard`, `AiActionConfirmation`, `ProxySection`,
  `TimelineBar`, and the whole `ui/screens/TimetableScreen.kt` file).
- Screen chrome is **partially duplicated**: `taskTypeLabel` and
  `priorityLabel` exist twice with **divergent fallback branches**;
  `hamHeaderText` is re-implemented privately in `TodayScreen`.
- Only 5 of 24 destinations have a loading state; only 12 have an empty state;
  `guide`, `chat`, `pomodoro` and `more` have none of empty/loading/error.

### Known Bugs

21 findings are recorded in `OBSERVED_BUGS.md`. Severity distribution:
**0 CRITICAL, 3 HIGH, 12 MEDIUM, 6 LOW**. `OBSERVED_BUGS.md` states the severity
rubric and explains why nothing met the CRITICAL bar — the two destructive paths
affect derived data, and the security finding is gated behind an opt-in toggle
and a passphrase.

- **BUG-001 (HIGH, reproduced on device).** The weekly planner **schedules work
  into past dates and destroys the current day's plan.** `PlanService.generateWeekly`
  builds a window from Saturday, so on 6 days out of 7 the window contains
  already-past days; `AutoPlanner` applies its past-guard **only** when
  `dateIso == todayIso`, so earlier days fall through to `earliest = dayStart`.
  Observed: one tap on the Today screen's «برنامه هفتگی» button deleted the
  legitimate at-risk chunk for 2026‑10‑06 and replaced it with a block dated
  **2026‑10‑03**. The UI reported success.
- **BUG-003 (HIGH, reproduced on device).** The **«بیشتر» bottom-navigation tab
  does not go to the More hub** — after any More sub-page has been opened,
  tapping More re-opens that last sub-page instead. The More hub (the gateway
  to 12 further destinations) becomes unreachable from the primary navigation
  affordance; only the system Back button returns to it. Verified from all
  five tabs and for two different child routes.
- **BUG-002 (MEDIUM, reproduced).** The label **«برنامه هفتگی» appears twice on
  the Today screen** — the weekly-plan button and the timetable nav tab — with
  two unrelated meanings. This ambiguity is what made BUG-001 easy to trigger.
- **BUG-005 (MEDIUM, observed on device).** **Cold start mutates user data
  without notice.** `HamdarsApp.onCreate` runs `chellehService.evaluateAll()`
  on every launch; in this session it silently marked both of the owner's
  growth habits `FAILED` and created attempt‑2 replacements, purely because the
  app was opened.
- **BUG-018 (HIGH, static).** WebRemote binds a `ServerSocket` to the
  **wildcard address** with **no TLS**, so the bearer token, the passphrase and
  the full-database export all travel in cleartext to every peer on the LAN;
  `DELETE /api/courses/{id}`, `/api/sessions/{id}` and `/api/habits/{id}`
  perform destructive, unvalidated, un-undoable deletes.
- **BUG-004 (MEDIUM).** No bottom-nav tab renders as selected on any secondary
  route (`selected = currentRoute == tab.route`).
- Remaining: `ChatScreen.onNavigate` never wired so the AI "edit" prefill is
  silently dropped; the deck page's `loading` flag is set but never read;
  Habits renders its title twice; inert SHA-256 model verification;
  unbounded `ai_suggestions` growth; a documented `http://` LAN-endpoint
  feature that the network security config blocks; the false `AGENTS.md`
  DAO invariant; duplicated helpers with divergent branches; four dead-code
  files/blocks; six tests that silently pass when their git-ignored fixture is
  absent; `tooling/README.md` polluted with repeated `verify.sh` output;
  duplicate motion systems; `retryMax` never read; `ModelFetcher` never
  fetching a model.

### Technical Debt

Highest-impact items (full register in `TECH_DEBT.md`):

1. **No repository layer** — DAOs are the data API; 5 of 20 tables have no
   service at all, so validation has no home. *Why it matters: every future
   feature must either duplicate validation or invent a service, and the
   WebRemote path already skipped validation entirely.*
2. **Presentation layer bypasses ViewModels** — composables call
   `PomodoroService` statics and observe `PomodoroState` directly.
   *Why it matters: not testable without a device, and it is how the timer
   became the highest-risk area.*
3. **Form state lives in `remember`, not `SavedStateHandle`** — ~13 fields per
   form, 5 forms. *Why it matters: rotation or process death silently discards
   user input; this is the single most likely source of "lost work" reports.*
4. **Two motion token systems with conflicting values + 35 animation
   literals** — *why it matters: motion cannot be changed globally or audited;
   the 2026‑09‑27 RTL lesson shows visual verification must be done against a
   reference, and inconsistent tokens defeat that.*
5. **God files** — `TodayScreen.kt` 1 331 lines mixing ViewModel + 700-line
   timeline + 5 dialogs; `VocabDeckScreen.kt` 970; `ChatScreen.kt` 754;
   `WebApi.kt` 662; `EnhancedPersianParser.kt` 612.
6. **Zero UI tests** — `ui-test-junit4` and `espresso-core` are declared but
   **never imported by any test**; no screenshot testing (Paparazzi/Roborazzi
   absent), no Robolectric. 92 tests under `ui/` are pure-function tests.
   *Why it matters: every layout, RTL, empty-state and accessibility defect is
   undetectable by the automated suite; the project has been relying on manual
   device inspection plus `fontscale_sweep.py`.*
7. **`instrumented` tests are outside the gate** — `verify.sh` runs only
   `testDebugUnitTest`, so the 5 Room **migration** tests and the 3 perf tests
   never run in the standard gate (and `connectedAndroidTest` is barred by
   policy, which is correct, but there is no replacement).
8. **Repository-wide string duplication of Persian labels and helpers**
   (duplicated `priorityLabel` with different fallbacks, per-screen
   `MoreItem`/`PaperRow` re-implementations).
9. **No Android Lint, no ktlint/detekt, no CI** — every gate is manual.
10. **A fresh clone cannot build** (JDK 17 is git-ignored; default JDK is 11).

### Major Risks

Full register in `RISK_REGISTER.md`; the highest-impact are:

- **RISK-001 — legacy-data preservation is the single point of failure.**
  The owner's real data lives only on one physical device plus a git-ignored
  `recovery/backup/`; `allowBackup="false"`; `connectedAndroidTest` has wiped
  it twice historically. Any schema change, any destructive migration, any
  uninstall is unrecoverable. Probability of being triggered by ordinary work:
  **high**. Impact: **irreversible data loss**.
- **RISK-002 — `fallbackToDestructiveMigrationOnDowngrade()`** means any schema
  downgrade silently **destroys the entire database**. One `versionCode`
  rollback wipes everything. (`di/AppModule.kt:37`.)
- **RISK-003 — data mutation on cold start.** `evaluateAll()` +
  `scheduleAll()` run on every launch and can rewrite rows with no undo
  (observed, BUG-005).
- **RISK-004 — navigation fragility.** A single `NavHost` with
  `saveState`/`restoreState` has already produced a tab that cannot reach its
  own hub (BUG-003); every future destination inherits that fragility.
- **RISK-005 — hidden architectural coupling.** Services do not exist for
  `courses`/`sessions`/`habits`, so the unauthenticated-by-network local HTTP
  API performs destructive deletes with no validation and no undo.
- **RISK-006 — insufficient test coverage where it matters.** No UI tests at
  all; the migration tests never run in the gate.
- **RISK-007 — state restoration.** Form state in `remember`; process death or
  rotation loses input; only 2 ViewModels use `SavedStateHandle`.
- **RISK-008 — network/cleartext assumptions.** Manifest-wide
  `usesCleartextTraffic="true"`, a wildcard-bound plaintext server, and a
  documented `http://` endpoint path that the network security config
  contradicts.
- **RISK-009 — build reproducibility.** No JDK 17 in a fresh clone; mirror-only
  repositories; `--offline`-dependent workflow.
- **RISK-010 — a 1.49 GB on-device model** is installed and `READY` on the
  owner's device, and `LocalAiProvider` requires ≥1 GiB free RAM per inference.
  Any future local-model work interacts with real storage and RAM pressure.
- **RISK-011 — irreversible UI refactors.** With zero UI tests, a redesign
  cannot be regression-tested; and the 2026‑09‑27 RTL incident shows RTL bugs
  survive visual review.

### Unknowns

Explicitly **not** determined in Phase 0:

1. **Android Lint result** — unrunnable offline (`lint-gradle:31.5.2` not
   cached). No static-analysis verdict exists.
2. **Whether the 15 instrumented tests currently pass.** `MigrationTest` (5),
   `BackupCompatTest` (4), `VocabBackupTest` (2), `VocabQueuePerfTest` (1),
   `VocabQueuePerf10kTest` (2), `ModelBenchTest` (1) were **not run**:
   `connectedAndroidTest` uninstalls the app and `AGENTS.md` bars it without a
   secured backup. Their last recorded results are in `TEST_REPORT.md`, which
   this phase did not re-verify.
3. **Whether `https://opencode.ai/zen/v1` is still reachable** and whether the
   configured remote AI path works today. No AI request was issued (that would
   spend the owner's tokens and send course names off-device). The owner's
   config is `mode=REMOTE`, `sendCourseNames=1`.
4. **Why the two growth habits had zero `daily_bites` yet stayed `ACTIVE` for
   ~30 days** before failing on the first launch after a gap. Whether the
   failure date should be the actual missed day rather than "today" is
   **UNKNOWN** and needs the Phase 1 audit.
5. **Whether `ModelBenchTest` ever passed on this device** and what on-device
   inference latency really is now (the code quotes 43.3 s/turn at 2.07 GB).
6. **No emulator.** `system-images/` is absent, so no AVD, no headless UI
   testing, and no way to exercise a clean-install first-run without touching
   the owner's device.
7. **The `Secure Folder` (user 150) is opaque to adb** — `pm list packages`
   raises `SecurityException: Shell does not have permission to access user
   150`. Whether a second HamDars install or data exists there is **UNKNOWN**.
8. **Exact behaviour of the NavController `saveState`/`restoreState`
   interaction** behind BUG-003. The *symptom* is reproduced deterministically;
   the precise internal mechanism is inferred from
   `HamdarsNavApp.kt:191-195` and is **not** proven. Needs an instrumented
   reproduction in Phase 1.
9. **Accessibility conformance.** No accessibility tooling, no
   `Accessibility Scanner` run, no automated contrast audit beyond
   `TokenContrastTest`. TalkBack behaviour is **UNKNOWN**.
10. **Performance.** No profiling was done. Cold-start time, jank, recomposition
    counts, memory and DB latency are all **UNKNOWN**. The pomodoro
    "43.3 s/turn at 2.07 GB" figure is a code comment, not a measurement taken
    in this phase.
11. **Real-world crash/ANR history.** `logcat` only covers this session
    (0 FATAL). Whether the app has crashed for the owner previously is
    **UNKNOWN** from the repository; `BUG_REPORT.md` exists but was not
    audited as evidence in this phase.
12. **Whether the 16 in-code `Compose @Preview`s (if any) are exercised** —
    **UNKNOWN**; preview usage was not audited.

---

## Companion documents

| File | Contents |
|---|---|
| `SCREEN_INVENTORY.md` | 24 navigation destinations + every dialog/sheet/overlay, with state owner and data source |
| `FEATURE_INVENTORY.md` | FEATURE-001…026 with state and test coverage |
| `DATA_BASELINE.md` | 20 entities, 15-table row-count digest, migrations, read/write paths, risks |
| `NAVIGATION_BASELINE.md` | full graph, arguments, back behaviour, state restoration, BUG-003 |
| `UI_BASELINE.md` | theme, tokens, kit, strengths and inconsistencies |
| `OBSERVED_BUGS.md` | BUG-001…021 with severity and evidence |
| `TECH_DEBT.md` | debt by category, with why each matters |
| `RISK_REGISTER.md` | RISK-001…011 with probability/impact/evidence |
| `BASELINE_SUMMARY.json` | machine-readable summary |
