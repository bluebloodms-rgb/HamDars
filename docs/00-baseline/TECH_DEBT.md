# HamDars — TECHNICAL DEBT (Phase 0)

> Classified by category. Each item states **what it is**, **the evidence**,
> and **why it matters**. No large redesign is proposed — that belongs to a later
> phase. Effort estimates are deliberately omitted, because sizing work without
> the Phase 1 audit would be guesswork.

Severity is impact on *future change*, not present-day brokenness.

---

## 1. Architecture

### DEBT-ARCH-1 — There is no repository layer (HIGH)
**What.** Only `SettingsRepository` exists. Every other screen reads and writes
**DAOs directly**, and **5 of the 20 tables have no service at all**
(`courses`, `sessions`, `fixed_blocks`, `habits`, `habit_checks`).

**Evidence.** `data/repo/` contains exactly one file. Direct DAO writes:
`CoursesScreen.kt:69-71`, `CourseDetailScreen.kt:120,130-171`,
`timetable/TimetableScreen.kt:99`, `FixedBlocksScreen.kt:68,71`,
`HabitsScreen.kt:105,108,111`, `TodayScreen.kt:362-363,462`.

**Why it matters.** There is nowhere to put a business rule about a course, a
class meeting or a weekly habit except a ViewModel or the HTTP layer — and that
is precisely what happened: `WebApi` deletes courses, sessions and habits with
**no validation at all** (BUG-014, BUG-018). Every future feature must either
duplicate validation or invent a new service, and the second option has already
produced inconsistency (`VocabService` is excellent, `TaskService` is partial,
three tables have nothing).

### DEBT-ARCH-2 — Three overlapping vertical stacks, not one architecture (MEDIUM)
**What.** The app contains `app`, `ai/` (33 files with its own entities, DAO,
repositories, HTTP, proxy, safety, settings) and `webremote/` (8 files with its
own entities, DAO, auth, HTTP server). `ai/` even declares its own
service-facing interfaces so `service/` never imports `ai/`
(`ai/agent/AiServices.kt:41-48`).

**Evidence.** Package tree of `app/src/main/java/com/hamdars/app`.

**Why it matters.** The boundary is defensible and documented, but a reader must
learn three data-access styles, and cross-cutting concerns (validation,
serialisation, secrets) are solved three times. Any decision about "where does
X go" is ambiguous.

### DEBT-ARCH-3 — Presentation-layer code bypasses ViewModels and DI (HIGH)
**What.** Composables call service statics and observe singletons directly:
`PomodoroScreen.kt:151,162,169,175,181` calls
`PomodoroService.start/pause/resume/skip/reset(context, …)`;
`TaskDetailDialog.kt:43-44` observes `PomodoroState`;
`HamdarsNavApp.kt:105,123` reads `GateViewModel.store` directly.
`PomodoroScreen` is also the only screen that obtains its ViewModel **inside the
composable body** (`:76`) instead of as a default parameter.

**Why it matters.** Not testable off-device, and it is why the pomodoro — the
highest-risk feature in the repository — has no UI-level automated coverage at
all. It also means a future change to timer control has no seam.

### DEBT-ARCH-4 — One module, no feature boundaries (MEDIUM)
**What.** Every feature's presentation, ViewModel and DAO access live in
`app/src/main`. There is no `:core`, `:data`, `:feature:*`, `:designsystem`, or
`testFixtures` module.

**Evidence.** `settings.gradle.kts:34` — `include(":app")`.

**Why it matters.** A redesign phase cannot be staged as independent vertical
slices with their own build gates, which `docs/AI_HANDOFF.md` §7 explicitly
requires ("Each slice should be buildable and testable"). Build times are
already 9–11 minutes for a single module with R8.

### DEBT-ARCH-5 — Inconsistent service naming (LOW)
**What.** `TaskService`, `PlanService`, `ChellehService`, `VocabService`,
`BackupService` are `class … @Inject constructor` singletons, but `BackupVm`,
`MoreVm`, `SettingsVm`, `WebRemoteVm` and `BackupVm` use the `Vm` suffix with
**no ViewModel suffix**, and `QuickAddViewModel` lives in `ui/screens/ai/` while
`ChatViewModel` lives in `ai/chat/`.

**Why it matters.** Trivial individually; collectively it makes "where does this
live" unanswerable without grepping.

---

## 2. State management

### DEBT-STATE-1 — Form state in `remember`, not `SavedStateHandle` (HIGH)
**What.** Five forms hold 7–13 `remember` fields each and **none** is saved:

| Form | Fields | File:line |
|---|---|---|
| `TaskFormDialog` | 13 | `ui/screens/TaskFormDialog.kt:55-97` |
| `ChellehWizardScreen` | 13 | `ui/screens/chelleh/ChellehWizardScreen.kt:104-116` |
| `CourseFormDialog` | 10 | `ui/screens/courses/CourseFormDialog.kt:32-50` |
| `SessionFormDialog` | 7 | `ui/screens/courses/SessionFormDialog.kt:43-51` |
| `AiSettingsViewModel` | 13 `mutableStateOf` | `ui/screens/ai/AiSettingsViewModel.kt:95-161` |

`SavedStateHandle` is used by exactly **two** ViewModels, and only to read a
navigation argument (`CourseDetailViewModel.kt:61`,
`ChellehDetailViewModel.kt:76`).

**Why it matters.** Any configuration change — rotation, **font-scale change**,
**dark-mode toggle**, locale change — silently discards user input. On this
device `font_scale` and night mode are user-adjustable at any moment, and the
Chelleh wizard is 6 steps long. This is the single most likely source of
"the app lost my work" reports, and it is invisible to the current test suite
because there are no configuration-change tests.

### DEBT-STATE-2 — Mixed state mechanisms (LOW–MEDIUM)
**What.** Alongside `StateFlow` the codebase uses `remember { mutableStateOf }`
in composables, `mutableStateOf` as ViewModel fields, a plain `var` on a
ViewModel (`VocabDeckViewModel.deckId`, `VocabDeckScreen.kt:114`), and
`collectAsState()` mixed with `collectAsStateWithLifecycle()`.

**Why it matters.** `CalendarViewModel` holds the selected day in the ViewModel
(`CalendarScreen.kt:106-111`); `VocabDeckViewModel.deckId` is a `var` set from a
composable parameter, so a configuration change before `load()` completes can
leave it pointing at deck 0. Lifecycle-aware collection is not applied
uniformly, so some screens collect without stopping when backgrounded.

---

## 3. UI

### DEBT-UI-1 — Two motion token systems with conflicting values (MEDIUM)
See **BUG-010**. `HamMotion` (180/300 ms, spring 0.78/520) vs `Motion`
(240/320 ms, spring 0.85/380), **mixed in one expression** in
`HamPress.kt:47-49`, plus 35 raw animation literals.

**Why it matters.** Motion is the part of a UI that screenshots cannot verify
and unit tests do not cover. Two token sets plus 35 literals mean motion cannot
be changed globally, and the AGENTS.md RTL/motion rule has no single place to
be enforced.

### DEBT-UI-2 — Nine unused design-system components (MEDIUM)
See **BUG-007**. `HamNavBar` is the sharpest case: the app's own nav component
is unused while production duplicates its colours by copy-paste
(`HamdarsNavApp.kt:219-225`).

**Why it matters.** About a third of the kit's exported surface is unverified in
production. The debug gallery is the only other render site and has already
drifted, so the gallery cannot be trusted as a spec.

### DEBT-UI-3 — Four sheet/dialog mechanisms, unfinished migration (MEDIUM)
See **BUG-011**.

**Why it matters.** New screens have no rule for which to use, and the two
wrappers already differ in shape, scroll ownership, padding and save-label
behaviour — so a screen migrated from one to the other changes visually.

### DEBT-UI-4 — Inconsistent empty / loading / error coverage (MEDIUM)
**What.** 12 of 24 destinations have an empty state, **5** have a loading state,
and **4** (`more`, `chat`, `pomodoro`, `guide`) have none of the three. Where
error text exists it is often a plain `Text` rather than the `InlineError`
primitive (`VocabDeckScreen.kt:420-424`, `VocabReviewScreen.kt:382-385`).
`VocabDeckViewModel.Ui.loading` is set but never read (**BUG-008**).

**Why it matters.** Perceived reliability differs screen to screen; several
screens can look simply broken while loading. It also means a redesign cannot
rely on consistent state skeletons.

### DEBT-UI-5 — Duplicated UI helpers and labels (MEDIUM)
See **BUG-012**: `priorityLabel` and `taskTypeLabel` duplicated (with a
**divergent** `else` branch), `hamHeaderText` re-implemented privately,
bottom-nav colours copy-pasted, weekly report implemented twice
(`core/report/WeeklyReport.kt` and `webremote/WebApi.kt:595-628`).

**Why it matters.** Persian terminology consistency is enforced by
`audit_strings.py` at the **string** level only, so Kotlin-level duplication
slips through — and a divergent `priorityLabel` means the same task can show two
different words depending on the screen.

### DEBT-UI-6 — No responsive layout strategy (MEDIUM)
**What.** The app declares no `screenOrientation` and has **no**
`WindowSizeClass`, no width-dependent layout and no landscape variant. Two
screens take a non-scrollable page wrapper: `HamPage(scrollable = false)` at
`PomodoroScreen.kt:122` and `VocabReviewScreen.kt:205`.

**Observed.** On this device in **landscape** (≈891 × 411 dp usable, with the
bottom bar consuming roughly 90 dp of that) the Today screen rendered with the
timeline card visibly clipped and a scroll indicator. Whether that is a defect or
an artefact of an unusual configuration is **UNKNOWN** — the owner may simply
have been holding the phone sideways — and it is **not** filed as a bug. But the
absence of any responsive strategy is a fact, and it will matter the moment a
redesign introduces wider layouts.

**Why it matters.** DESIGN_SPEC §11 asks for font-scale responsive behaviour, but
there is no equivalent for viewport shape, and landscape is a state the app has
clearly never been designed against.

### DEBT-UI-7 — Accessibility is convention, not enforcement (MEDIUM)
**What.** The kit does the right things (48 dp targets, `Role.Button`,
`Role.Checkbox`, `contentDescription`, `clearAndSetSemantics` on the decorative
margin rule, an urgency ramp that never relies on colour alone). But there is
**no** accessibility test, no `Accessibility Scanner` run, no consolidated
`Modifier.semantics` strategy, and **no `LiveRegion`** for async results such as
the planner message, the backup result or the AI advisor.

**Why it matters.** With no Compose UI tests and no a11y tooling, nothing
regresses silently but nothing is verified either.

---

## 4. Data

### DEBT-DATA-1 — Data mutates merely by opening the app (HIGH)
See **BUG-005**: `HamdarsApp.onCreate` runs `chellehService.evaluateAll()` on
every cold start and can mark habits `FAILED` and create new attempts, with no
notice and no undo. `MainActivity.onCreate` also runs `scheduleAll()`.

**Why it matters.** It means "just open the app" is a write operation on the
one dataset with no backup. It also makes Phase 1 debugging hazardous: launching
the app to observe a bug can itself change the data being debugged.

### DEBT-DATA-2 — Non-destructive migrations are excellent; the downgrade path is not (HIGH)
**What.** Migrations 1→2 … 5→6 are complete, gapless, non-destructive, fully
exported (`app/schemas/…/{1..6}.json`, all tracked) and validated on-device by
5 `MigrationTest` cases with `validate = true`. That is genuinely good work.

Against that: `di/AppModule.kt:37` uses
**`fallbackToDestructiveMigrationOnDowngrade()`**, which **silently destroys the
entire database** if an older build is installed over a newer one — and
`versionCode` is still `1`.

**Why it matters.** The most valuable asset in the project is protected in the
upgrade direction and completely unprotected in the downgrade direction. Any
schema-version iteration later in this programme must not increase that exposure.

### DEBT-DATA-3 — Two date representations coexist (LOW)
**What.** Almost everything stores ISO strings (`yyyy-MM-dd`,
`yyyy-MM-ddTHH:mm`); the vocab module stores **epoch days** (`dueEpochDay`) and
**epoch millis** (`createdAt`, `reviewedAt`); times are **minutes-from-midnight
Ints** in the planner and timetable.

**Why it matters.** Documented and deliberate, and it keeps the data layer
locale- and UI-agnostic. But any cross-table SQL — which a Life-OS phase will
want, e.g. "what did I do today" — must convert three representations, and the
backup/import path has to reproduce all of them exactly. It already carries two
date *conventions* (`0=Saturday` day-of-week, plus a `dayMask` bit field on
`fixed_blocks`).

### DEBT-DATA-4 — Missing foreign keys leave orphans by design (MEDIUM)
**What.** `tasks.courseId`, `study_logs.courseId`, `study_logs.taskId`,
`vocab_decks.courseId` and `vocab_decks.habitId` are plain `Long?` with **no
FK**. `tasks.courseId` carries no index beyond the declared one on
`tasks(courseId)`.

**Why it matters.** Deleting a course silently orphans its tasks and decks.
`VocabDeck`'s KDoc justifies the missing FK as "decks survive course deletes",
which is intentional for vocab — but the same pattern applied to `tasks` means
tasks become invisible rather than deleted, with no user-visible explanation.
(Only `plan_chunks.taskId` is handled well: FK `ON DELETE SET NULL`.)

### DEBT-DATA-5 — Dead schema surface (LOW)
`ai_remote_config.retryMax`, `ai_local_model.sourceUrl`,
`AiSettings.consentAt` semantics, `ai_*` `status` values
(`DOWNLOADING`, `VERIFYING`) with no downloader, and `Settings.semesterStartDate`
/ `semesterEndDate` whose consumers were not identified in this phase.
Persisted columns with no readers are schema obligations without behaviour, and
every one of them must be carried through future migrations.

---

## 5. Networking

### DEBT-NET-1 — WebRemote's security posture (HIGH)
See **BUG-018**. Wildcard bind, no TLS, no `Host` validation, an unbounded
thread pool, rate limiting on the login route only, and destructive deletes
reachable by any authenticated client.

**Why it matters.** It is the largest attack surface in the app, it is 8 files
of hand-rolled HTTP/1.1, and it holds the only in-app path to bulk data export.
Any future feature exposed over it inherits the same posture unless that changes
first.

### DEBT-NET-2 — No networking library, by necessity (LOW)
**What.** `HttpURLConnection` + Gson, hand-rolled, deliberately chosen because
neither OkHttp nor Retrofit was in the offline Gradle cache
(`ai/model/ModelFetcher.kt:43-46`).

**Why it matters.** Not a defect — the choice is documented and the tests are
strong (`ModelFetcherTest` 18, `ConnectionProbeTest` 13, `RemoteRedirectTest` 5,
`ProxyRoutingTest` 6, all against real `ServerSocket`s). But it is
**environment-coupling debt**: a build that can reach the network may be tempted
to add a library, which would change caching, redirect and timeout behaviour
that is currently covered by those tests. Redirects are deliberately never
followed (`CappedHttp.kt:98`) — a behaviour a standard client would silently undo.

### DEBT-NET-3 — Documentation contradicts the network configuration (MEDIUM)
See **BUG-017**: the manifest claims cleartext exists for a LAN `http://`
endpoint; the network security config blocks it; and the promised settings
warning is a dead function.

**Why it matters.** It is a good example of the class of debt this repository is
prone to — a comment or KDoc asserting a behaviour that no longer exists, in a
codebase whose comments are otherwise unusually careful. It erodes trust in the
documentation that is otherwise a strength.

### DEBT-NET-4 — A JVM-wide `Authenticator` is installed process-wide (MEDIUM)
`ProxyAuthenticator.install()` calls `java.net.Authenticator.setDefault` once per
process (`ai/proxy/ProxyAuthenticator.kt:54-56`), because Android's API has no
`getDefault` so it cannot be scoped. It answers **only** `RequestorType.PROXY`
challenges and SOCKS5 credentials are refused up front to avoid leaking them to
other sockets — including the WebRemote listener.

**Why it matters.** Correctly reasoned and commented, but it is a
process-global side effect that any future HTTP surface inherits implicitly.

---

## 6. Testing

### DEBT-TEST-1 — Zero UI tests, while declaring two UI test libraries (HIGH)
**What.** `androidx.compose.ui:ui-test-junit4` (`app/build.gradle.kts:129`) and
`androidx.test.espresso:espresso-core` (`:128`) are declared and **imported by
no test**. There is no `createComposeRule`, no `onNodeWithText`, no
`onNodeWithTag`, no `onNodeWithContentDescription`. **Zero** screenshot tests
(Paparazzi and Roborazzi both absent). **Zero** Robolectric — which is why the
629 JVM tests are pure-logic only, as `EndpointClearTest.kt:14-16` documents.

**Evidence.** Grep across both source sets: 0 hits for any of those symbols.

**Why it matters.** Every defect in §3 — RTL, clipping, empty/loading/error
coverage, accessibility, dark mode, font scale — is undetectable by the
automated suite. The project compensates with a manual device-inspection culture
and one measurement tool (`fontscale_sweep.py`), which is admirable but does not
scale and does not survive a redesign. **This is the single biggest obstacle to
redesigning this app safely.**

### DEBT-TEST-2 — The migration tests are outside the gate (HIGH)
**What.** `tooling/verify.sh:62` runs only `:app:testDebugUnitTest`. The 15
instrumented tests — including all **5 Room migration tests** and the 3 perf
tests — never run in the standard verification, and `connectedAndroidTest` is
barred by policy without a secured backup.

**Why it matters.** The schema story is the most valuable asset in the project
and the least continuously verified. `pretest_backup.sh` exists to make those
tests runnable safely; the two halves have never been joined.

### DEBT-TEST-3 — No reusable test infrastructure (MEDIUM)
**What.** There is **no** `testFixtures` source set, **no** `FakeAppClock`
class (13 anonymous implementations across 11 files), **no** shared `MainDispatcherRule`
(`Dispatchers.setMain` is done ad hoc in one file), and **no** shared fake DAOs —
**46** fake/support classes, every one `private` and nested inside the test that
uses it.

**Why it matters.** Test setup is duplicated 13 times for the clock alone, so a
change to the `AppClock` contract means editing 13 call sites, and two fakes can
silently disagree about behaviour.

### DEBT-TEST-4 — Tests can pass while asserting nothing (MEDIUM)
`GoldBackupShapeTest`'s 6 tests guard with `if (!goldFile.exists()) return`. The
fixture lives in `recovery/backup/`, which is **git-ignored**, so on any clone
other than this machine the 6 tests report **green while asserting nothing** —
and only **one** of the six prints a skip notice, despite the KDoc claiming it
skips "loudly".

**Why it matters.** It is a false-green gate on the one thing that validates the
owner's real backup shape. Its fix (fail loudly, or check the file in) is
obvious, but recording it is Phase 1's job.

### DEBT-TEST-5 — Test counts are not asserted anywhere (LOW)
The 629-test count appears only in `tooling/verify.sh`'s output line. Nothing
fails if a test class is deleted, and nothing records a floor.

---

## 7. Build system

### DEBT-BUILD-1 — A fresh clone cannot build (HIGH)
**What.** The bundled JDK 17 lives at `tooling/jdk-17.0.20.1+1` and
`tooling/jdk-*` is **git-ignored**. The machine's default `java` is **11**, and
AGP 8.5.2 refuses to run on 11. `gradle.properties:1-8` documents this and
commit `ae3c499` deliberately removed the hard-coded path — correctly, because a
non-existent `org.gradle.java.home` is a hard failure, not a fallback.

**Why it matters.** The fix traded an unbuildable-on-a-second-machine failure
for a clone-without-a-JDK failure. **A fresh clone today cannot build**, and the
build I ran required manually exporting
`JAVA_HOME=tooling/jdk-17.0.20.1+1`. A toolchain declaration
(`java { toolchain { languageVersion = 17 } }`, or a documented bootstrap step in
README) would close this. It also explains why the AGENTS.md banner warns about
exactly this.

### DEBT-BUILD-2 — No Android Lint, no static Kotlin analysis, no CI (HIGH)
**What.** `:app:lintDebug` fails with
`No cached version of com.android.tools.lint:lint-gradle:31.5.2` for offline
mode. `app/build.gradle.kts:58-62` disables `checkReleaseBuilds` for the same
reason. There is **no** ktlint, detekt or ktfmt, and **no** CI configuration
directory in the repository.

**Why it matters.** Every gate is manual and runs on one machine. A redesign
spanning many commits has no automated safety net beyond 629 pure-logic tests
that cannot see the UI at all. Combined with **DEBT-BUILD-1**, "it built on my
machine" is currently the only build evidence available to a reviewer.

### DEBT-BUILD-3 — Mirror-only repositories (LOW)
`settings.gradle.kts` depends on `maven.aliyun.com` and
`mirrors.cloud.tencent.com` because `dl.google.com` is unreachable here, and a
`resolutionStrategy.eachPlugin` hack rewrites the KSP plugin id to real
coordinates because its marker POM is missing.

**Why it matters.** Correct for this environment and honestly commented, but it
means dependency resolution depends on third-party mirrors and on a workaround
that will break silently if KSP's publishing changes. Combined with
`--offline`-first workflows, a fresh clone's first build is fragile.

### DEBT-BUILD-4 — Release is signed with the debug key (LOW)
`app/build.gradle.kts:35-37`, explicitly commented "Not for distribution."

**Why it matters.** Intentional, so the build can install perf builds on the test
device. It must not survive into an actual release, and it is worth a guard
before the programme ships anything.

---

## 8. Performance

### DEBT-PERF-1 — Nothing is profiled (UNKNOWN, flagged as debt)
No cold-start, jank, recomposition, allocation, memory or database-latency
measurement was taken in this phase, and no profiling infrastructure exists.

**What is known.** Single-module builds take **9–11 min** with R8 (measured this
session: unit tests 9 min 8 s, release 11 min). The app ships a **1.49 GB**
on-device model and `LocalAiProvider` gates inference on ≥1 GiB free RAM. The
app's own comment claims **43.3 s per turn at 2.07 GB resident**
(`ai/chat/ChatMessage.kt:69-73`) — a code comment, not a measurement from this
phase. `TodayScreen.kt` is 1 331 lines and composes a 700-line timeline.

**Why it matters.** The programme's own process puts Performance **after** QA and
Visual QA, so this is correctly sequenced. But there is currently **no baseline
to compare against**, so "we did not regress" cannot currently be demonstrated.

### DEBT-PERF-2 — God files concentrate the hot paths (MEDIUM)

| File | Lines | Concern |
|---|---|---|
| `ui/screens/TodayScreen.kt` | **1 331** | ViewModel + 700-line timeline + 5 dialogs + helpers; the app's landing screen |
| `ui/screens/vocab/VocabDeckScreen.kt` | 970 | 5 sheets + CRUD + CSV import/export |
| `ui/screens/chat/ChatScreen.kt` | 754 | streaming/streaming-state handling |
| `webremote/WebApi.kt` | 662 | 22 routes, direct DAO access |
| `ai/parse/EnhancedPersianParser.kt` | 612 | hand-written Persian NLP |
| `ui/screens/TasksScreen.kt` | 550 | 2 ViewModels + quick-add |
| `service/VocabService.kt` | 511 | the largest service |
| `ui/screens/ai/AiSettingsViewModel.kt` | 481 | 13 mutable state fields |

**Why it matters.** Every one mixes concerns, which is why tests for them are
pure-function tests of extracted helpers rather than tests of the class. It also
makes a redesign of any one screen a large, conflict-prone diff.

### DEBT-PERF-3 — `Handshake`-free but unbounded work in a couple of places (LOW)
`WebServer` uses an unbounded `newCachedThreadPool` (BUG-018 #8).
`VocabDeckViewModel` materialises `dao.cardsInDeck(deckId)` — whole `VocabCard`
rows including `front`/`back`/`example` strings — for the deck page, whereas the
session queue deliberately uses a 4-column projection (`VocabQueueRow`,
`VocabEntities.kt:75-85`) precisely to avoid that. The projection's own KDoc
cites a 10 000-card scenario; the deck page does not use it.

---

## 9. Maintainability

### DEBT-MAINT-1 — Tooling documentation is corrupted (MEDIUM)
See **BUG-013**: `tooling/README.md` contains the whole `verify.sh` output —
including a `verify: FAIL` line and a stale "613 tests" — pasted **five times**,
having destroyed five section headings.

**Why it matters.** In a repository whose entire quality argument rests on
"every claim can be re-run from a fresh clone", the tooling README currently
asserts that `verify.sh` is **untracked** and that the suite has 613 tests. Both
are false. `gen_status.sh` has a `--self-check` precisely because a similar
accident destroyed content twice — the same failure mode, in a script with no
equivalent guard.

### DEBT-MAINT-2 — Documentation drifts from code (MEDIUM)
Three concrete instances, all in this phase's evidence:
- `AGENTS.md`'s DAO invariant is false for WebRemote (**BUG-014**).
- The manifest's cleartext justification is false (**BUG-017**).
- `Tooling/README.md`'s verification record is false (**BUG-013**).
- `HamTileMark`'s docstring claims a call site that does not exist.

**Why it matters.** The repository's comments are, on balance, **unusually good**
— measured WCAG decisions, recorded regressions, documented trade-offs, reasons
preserved in KDoc. That makes the false ones actively misleading, because a
reviewer has learned to trust them. `audit_strings.py` checks *strings*; nothing
checks *claims*.

### DEBT-MAINT-3 — `Migrations.kt` structure is a review hazard (LOW)
The v1→v2 KDoc (`:6-10`) is stranded above the v3→v4 KDoc (`:11`), the
declarations are no longer in numeric order, and three are written
`val MIGRATION_x_y = object : Migration(a, b) {    override fun ...` on one line
(`:76`, `:92`, `:102`). It compiles and behaves correctly.

**Why it matters.** Migrations are the highest-stakes file in the repository and
the one most likely to be edited under time pressure. Out-of-order, unlabelled
declarations in that file are a real hazard.

### DEBT-MAINT-4 — No schema-change protocol (MEDIUM)
There is no documented, enforced sequence for changing the database: no policy
on `exportSchema` diff review, no requirement that a new `N+1.json` be committed,
no rule that `fallbackToDestructiveMigration` must never be introduced, and no
pre-change export requirement.

**Why it matters.** Given RISK-001 and DEBT-DATA-2, the absence of a written
protocol is the difference between a recoverable mistake and an unrecoverable
one.

### DEBT-MAINT-5 — 46 private fakes, 13 inline clocks, no fixtures module (MEDIUM)
See **DEBT-TEST-3**.

### DEBT-MAINT-6 — Two conventions for the same concept (LOW)
Day-of-week is `dayOfWeek: Int` on `sessions`/`plan_chunks`-adjacent logic but a
`dayMask: Int` bitfield on `fixed_blocks`; `SessionType`/`TaskType`/
`TaskPriority`/`PlanSource`/`PlanStatus`/`StudySource`/`BiteKind`/`HabitKind`/
`ChellehMetric`/`GrowthStatus`/`ChellehStatus`/`SessionType`/`AiMode`/
`AiCapability` are all **stringly-typed** columns holding `.name` values with no
persistence type converter.

**Why it matters.** Stringly-typed columns are readable in the DB and tolerant of
new enum members, but a renamed or removed enum constant silently changes stored
data with no migration, no compile error and no runtime validation. This is
already latent: `ChellehWizardViewModel` and `VocabReviewScreen` both
`runCatching { BiteKind.valueOf(...) }` because a bad stored value is expected.

---

## Debt summary

| Category | HIGH | MEDIUM | LOW | Notable |
|---|---|---|---|---|
| Architecture | 3 | 2 | 1 | no repository layer; presentation bypasses DI |
| State | 1 | 1 | – | form state in `remember` |
| UI | – | 7 | – | dead kit, 4 sheet mechanisms, no responsive strategy |
| Data | 2 | 2 | 2 | cold-start mutation; destructive downgrade |
| Networking | 1 | 2 | 1 | WebRemote posture |
| Testing | 2 | 3 | 1 | **zero UI tests**; migrations outside the gate |
| Build system | 2 | – | 2 | **fresh clone cannot build**; no lint, no CI |
| Performance | – | 1 | 1 | nothing profiled |
| Maintainability | – | 3 | 3 | documentation drift |

**The three that most constrain the next phases:**
**DEBT-TEST-1** (no UI tests) — a redesign cannot be regression-tested;
**DEBT-ARCH-1** (no repository layer) — new features have nowhere to put rules;
**DEBT-DATA-1 + RISK-001** — the data has one copy and mutates on launch.
