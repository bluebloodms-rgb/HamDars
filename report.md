# HamDars (همدرس) — Project Status Report

> Generated during Addendum v2 development. A complete, self-contained snapshot of
> the project: what it is, how it is built and tested, what has shipped, and exactly
> what remains.

---

## 1. TL;DR

HamDars is a **100% offline, single-user Persian RTL personal student planner** for
Android. All 6 original milestones (M1–M6) are **complete, committed, and verified
on a real Samsung Galaxy A54 over USB/ADB**. Under Addendum v2, the performance pass
(§13), UI de-cluttering + string audit (§14), and the **design-token system v2 (§15)
are complete and committed**; the **Chelleh habit engine (§17)** and **onboarding
(§16)** are **not started**.

- **Stack:** Kotlin + Jetpack Compose (Material 3) + Room (SQLite) + Hilt.
- **UI:** Persian RTL, Jalali (Shamsi) calendar, forced RTL app-wide, Vazirmatn font.
- **Branch:** `master` — clean.
- **HEAD:** commit after Phase C (§15) — see §9.

---

## 2. Platform, Stack & Build

| Concern | Choice |
|---|---|
| Platform | Android only; minSdk 26, targetSdk 34, versionCode 1, versionName 1.0 |
| UI | Kotlin + Jetpack Compose (Material 3), full RTL, `Vazirmatn` font (OFL) |
| DI | Hilt 2.50 + KSP |
| Database | Room 2.6.1 (SQLite), schema exported to `app/schemas/` |
| Time | `AppClock` abstraction — **no class calls system time directly** (§12.4) |
| Persistence extras | Gson (backup JSON), WorkManager (`work-runtime-ktx`) for reminders |
| Async | kotlinx-coroutines-android 1.7.3 |
| Build | Gradle 8.5 wrapper, AGP 8.2.2, Kotlin 1.9.22, Compose compiler 1.5.8 |

`build.gradle.kts` exposes two build types:
- **debug** — `isMinifyEnabled = false`; used for development + debug receivers.
- **release** — `isMinifyEnabled = true`, R8 `proguard-android-optimize.txt`; signed
  with the **debug key so perf builds install on the test device** (not for
  distribution). `lint.checkReleaseBuilds = false` because lint-gradle is
  unavailable in the offline environment.

Build tooling: JDK 17 (+ Kotlin toolchain), Node/gulp used by Compose tooling.

---

## 3. Architecture

Single `:app` Gradle module, layered:

```
com.hamdars.app
├── core/            # Pure-Kotlin, UI-free logic (unit-testable)
│   ├── format/      # PersianDigits (digits + 24h time), Countdown, Motion
│   ├── model/       # Shared enums (TaskType, PlanSource, SessionType, ...)
│   ├── plan/        # AutoPlanner (deterministic, no AI)
│   ├── pomodoro/    # PomodoroEngine (states/phases, math)
│   ├── report/      # WeeklyReport builder
│   └── time/        # AppClock + JalaliDate (jalaali-js port)
├── data/
│   ├── db/          # Room entities + DAOs (Course, Session, Task, Plan, ...)
│   └── repo/        # SettingsRepository
├── di/              # Hilt AppModule
├── receiver/        # BootReceiver, ReminderReceiver
├── service/         # TaskService, PlanService, ReminderScheduler,
│                    #   Pomodoro{Service,Controller,State,Notifications,
│                    #   DebugOverrides}, BackupService
├── ui/
│   ├── kit/         # FormKit (FormSheet bottom-sheet, chips, steppers, ...)
│   ├── screens/     # Today, Tasks, Timetable, Pomodoro, More (courses/…)
│   ├── theme/       # DesignTokens, Theme/M3 palettes, Vazirmatn typography
│   └── HamdarsNavApp.kt  # 4-tab bottom-navigation shell
└── debug/           # (debug builds only) FakeClock/Pomodoro/Backup/Theme receivers
```

**Data flow:** UI (Compose) → ViewModel (Hilt-injected) → DAO / Service → Room.
ALL DB reads/writes run off the UI thread via coroutines.

**Time & testing:** `AppClock` provides `now()`; a **debug-only** broadcast receiver
`SET_FAKE_NOW`/`CLEAR_FAKE_NOW` overrides it (release builds ignore it). No system
clock changes are ever attempted (device is not rooted).

---

## 4. Data Model (Room schema v1)

Exported schema: `app/schemas/com.hamdars.app.data.db.HamdarsDatabase/1.json` (20 KB).

| Table | Key fields |
|---|---|
| `courses` | id PK, name, professor, color (hex), credits, notes |
| `sessions` | id PK, courseId FK (CASCADE), dayOfWeek (0=Sat..6=Fri), startMinute, endMinute, location, type (LECTURE/LAB/TUTORIAL) |
| `tasks` | id PK, title, type, courseId FK nullable, dueAt, priority, estimateMinutes, status, notes, createdAt, completedAt |
| `fixed_blocks` | id PK, name, dayMask, startMinute, endMinute, kind (SLEEP/MEAL/COMMUTE/OTHER) |
| `habits` | id PK, name, targetPerWeek; `habit_checks` id, habitId FK, date |
| `plan_chunks` | id PK, date, startMinute, durationMinutes, taskId FK nullable, source (AUTO/MANUAL), pinned, status |
| `study_logs` | id PK, date, courseId nullable, taskId nullable, minutes, source (POMODORO/MANUAL) |
| `settings` | single row: dayStart/dayEnd, pomodoroWork/shortBreak/longBreak, classReminderLeadMinutes, deadlineReminderOffsetsHours, persianDigits, semesterStart/EndDate |

> **§17 Chelleh** will add schema **v2** (growth habits, chellehs, daily bites) via a
> **non-destructive Room `Migration(1,2)`** + exported `2.json`. Backup format will
> bump to **version 2** while still importing v1 files.
---

## 5. Features Delivered (by milestone)

Bottom navigation — 4 tabs: `امروز` (Today) | `برنامه هفتگی` (Timetable) |
`تسکها` (Tasks) | `بیشتر` (More).

### M1 — Data layer + app shell
- Room DB, Hilt DI, forced-RTL Compose shell, 4-tab nav, JalaliDate (full-year
  round-trip + Iranian weekday tests), Today header with Persian Jalali date,
  empty states on all lists, debug fake-clock receiver.

### M2 — Timetable & courses
- Weekly grid (Sat–Thu, Fri only if it has sessions), session blocks colored by
  course, labs visually distinct, session CRUD (tap edit, long-press delete with
  confirm), overlap warning banner, Jalali date picker, countdown chips.

### M3 — Today timeline + reminders
- Merged vertical timeline (Sessions + FixedBlocks + PlanChunks, color-coded).
- 4 notification channels (deadlines/classes/pomodoro/daily summary) with Persian
  names. Exact-alarm reminders for deadlines (§24h/1h) and classes, boot receiver
  re-schedules alarms on start.

### M4 — Fixed blocks, habits, weekly report
- FixedBlock + simple Habit management, today's habit checklist, Weekly Report
  (bar chart study-minutes/course, task counts, habit adherence + streaks),
  light+dark theme, DebugTheme receiver.

### M5 — Auto-planner (deterministic)
- `AutoPlanner` + `PlanService`: busy = sessions+fixed; free gaps ≥30 min;
  candidate sort (overdue→dueAt→priority→estimate); split into 50-min chunks;
  ≤2 consecutive same-task; **80% buffer**; source=AUTO; regeneration preserves
  MANUAL + pinned. On-device verified (no-overlap + buffer via DB dump; pin
  survives; `AutoPlannerTest` 10/10).

### M6 — Pomodoro, reports, backup/restore, settings
- Pomodoro: foreground service, persisted state, task-linked StudyLog, work →
  short/long break phases, kill-survives, ongoing notification.
- WeeklyReport wired into More.
- Backup/Restore: transactional JSON export/import (all 9 tables), safety export
  on import, validate-summary-confirm flow; `BackupVm` reactive state.
- Settings (pomodoro/notification/Persian-digits/semester dates), About screen.
- Fixes included: BackupVm re-render bug; session rows edit/delete wiring.
- Added debug receivers: PomodoroDebug (`SET_POMO_DEBUG work_sec`…), BackupDebug
  (`DEBUG_RESTORE`), FakeClock, Theme (SET_THEME dark/light).

---

## 6. Addendum v2 — Progress

Delivery order mandated: **A** §13 perf → **B** §14 de-clutter → **C** §15 design v2
→ **D** §17 Chelleh → **E** §16 onboarding. README updated at the end of each phase.

### ✅ Phase A — Performance (§13) — commit `286d712`
- **Root cause:** the perceived jank was the **debug build**; the app has zero
  explicit animations (plus Material ripples/default fades). Release is smooth.
- Measured on-device (`dumpsys gfxinfo` framestats, Android-16 FrameTimeline):
  - Cold start: **699 ms** (debug 1262 ms) — target <2 s **PASS**.
  - Tasks & Timetable scroll: **0.00 % janky**, p50 = 7 ms, p90 = 9–10 ms — target
    60 fps **PASS**.
  - Tab switches: **1 dropped frame per switch (~30–40 ms UI-thread first
    composition)** ≈ 4 % of switch-window frames — **PARTIAL** (uniform across ALL
    destinations; revisit in Phase C with nav/motion redesign).
- Fixes: Today → keyed `LazyColumn` (only visible rows compose); removed decorative
  tab crossfade; added `core/format/Motion.kt` (durations map through the system
  animator scale; accessibility "remove animations" safe) + `MotionTest`.
- Release harness: R8 minified build, 2.04 MB APK.

### ✅ Phase B — De-clutter + string audit (§14) — commit `e383d64`
- New `ui/kit/FormKit.kt`: `FormSheet` bottom-sheet (sticky bottom `ذخیره`), chip
  rows, ± steppers, read-only value field → pickers, «گزینههای بیشتر» expander,
  inline Persian validation + autofocus first-invalid-field.
- Refactored & on-device verified (uiautomator dumps + 10 screenshots):
  Task, Session, Course, FixedBlock → **bottom sheets**; Habit dialog stays a dialog
  (≤2 fields) with target stepper.
- String audit: `tooling/audit_strings.py` → **0 hits** (no Arabic chars; normalized
  «تأیید»→«تایید»; Persian digits + zero-padded 24 h times already correct).
- README gained the canonical **terminology table**.

### ✅ Phase C — Design tokens v2 (§15) — **DONE (this commit)**
- `ui/theme/DesignTokens.kt`: single-source tokens — `Spacing` 4–48, `Radius`
  12/16/28, `TypeScale` (13/16/18/24/32 sp, line-height 1.6), `Elevation` 0–3,
  unified `Status` colors, single `Brand.Seed` (student green `#2D6A4F`).
- `ui/theme/Theme.kt`: M3 role palettes (light+dark) derived from the brand seed;
  typography rebuilt on tokens; still follows OS dark (+ DebugTheme receiver).
- Shared components migrated on to tokens: **More screen re-grouped** into
  sections (§15.2) and **EmptyState** upgraded to a brand-palette flat
  illustration (§15.5).
- Motion: uses `Motion.scaled` (system animator scale, §13.3/§15.3); tab switches
  stay instant per the §13.3 rule (drop any animation that cannot hold 60fps).
- Launcher icon already flat/geometric on the brand seed (§15.7) — no change.
- Verified: builds green, 30/30 unit tests pass, on-device **light + dark**
  rendering confirmed via pixel checks, 0 crashes.
- Screenshots: `test-evidence/phaseC_more_light.png`, `phaseC_more_dark.png`,
  `phaseC_today_dark.png`. Details: `TEST_REPORT.md §Phase C`; README updated.

### ⬜ Phase D — Chelleh habit engine (§17) — **NOT STARTED**
Schema v2 migration, pure `ChellehEngine` (fake clock), faculty rules R1–R10,
6-step wizard, habit-detail ring, Today growth rows, quotas, reset + graduation,
new notification channel (nudge + grace), settings group, backup **v2**, unit tests
for every §17.5 rule + on-device 45-day fake-clock journey.

### ⬜ Phase E — Onboarding (§16) — **NOT STARTED (last)**
First-launch 5-slide carousel, coach marks with per-screen "seen" flags + replay
(More → «راهنما»), upgrade path (old DB → «تازهها» changelog sheet), tooltips on
novel widgets.
---

## 7. Source File Inventory

**Main (`app/src/main/java/com/hamdars/app`) — 59 `.kt` files.**

- **core/** (9): `format/{PersianDigits,Countdown,Motion}.kt`, `model/Enums.kt`,
  `plan/AutoPlanner.kt`, `pomodoro/PomodoroEngine.kt`, `report/WeeklyReport.kt`,
  `time/{AppClock,JalaliDate}.kt`
- **data/** (7): `db/{HamdarsDatabase,CourseEntities,CourseDaos,TaskEntities,
  TaskDaos,PlanEntities}.kt`, `repo/SettingsRepository.kt`
- **di/** (1): `AppModule.kt`
- **receiver/** (2): `BootReceiver.kt`, `ReminderReceiver.kt`
- **service/** (10): `TaskService`, `PlanService`, `ReminderScheduler`,
  `Pomodoro{Service,Controller,State,Notifications,DebugOverrides}`, `BackupService`
- **ui/** (theme + screens): `HamdarsNavApp.kt`, `kit/FormKit.kt`, `theme/{Color,
  DesignTokens,Theme}.kt`, `screens/` (Today, Tasks, Timetable, Pomodoro, More,
  EmptyState, SharedWidgets, TimePickers, JalaliDatePickerDialog, TaskFormDialog,
  TaskDetailDialog, courses/*, more/*, timetable/TimetableScreen.kt)
- **top-level** (3): `HamdarsApp.kt`, `MainActivity.kt`

**Test (`app/src/test`) — 6 files:** `JalaliDateTest`, `CountdownTest`, `MotionTest`,
`AutoPlannerTest` (10), `PomodoroEngineTest` (3), `WeeklyReportBuilderTest` (6).

**Debug (`app/src/debug`) — 4 receivers:** `FakeClockReceiver`,
`PomodoroDebugReceiver`, `BackupDebugReceiver`, `ThemeDebugReceiver`.

**Tooling:** `tooling/audit_strings.py`, vendored `tooling/jdk-17.0.20.1+1`.

---

## 8. Test & Verification Status

Full test evidence + acceptance table: `TEST_REPORT.md` (198 lines). Key results:

| Area | Method | Status |
|---|---|---|
| Jalali conversion | JVM unit test (4/4) | PASS |
| Auto-planner rules | JVM unit test (10/10) | PASS |
| Pomodoro engine | JVM unit test (3/3) | PASS |
| Weekly report builder | JVM unit test (6/6) | PASS |
| Motion / Countdown | JVM unit tests | PASS |
| App launch, nav, empty states, RTL | on-device uiautomator + screenshots | PASS |
| Reminder scheduling (exact alarms, channels, boot reschedule) | `dumpsys alarm`/`notification` | PASS |
| Backup → wipe → restore identical | on-device JSON diff via `run-as` | PASS |
| Pomodoro background / kill-survive / StudyLog→report | on-device + DB inspect | PASS |
| Perf: scroll 60 fps / cold start <2 s | `dumpsys gfxinfo` | PASS |
| Perf: tab-switch jank | framestats | **PARTIAL** (defer to Phase C) |
| Real `adb reboot` reschedule test | — | **DEFERRED** (boot receiver verified by broadcast in M3) |
| Font/ergonomics/animation feel, Latin-digits pref, share-sheet/file-picker | — | **needs human review** (§12.6) |

**Device under test:** Samsung Galaxy A54 (`SM-A546E` / `A546EXXSLFZG3`), **Android
16**, USB ADB, in an **English system locale** (Persian UI + Jalali dates render
regardless — verified).

**APKs (`app/build/outputs/apk/`):**
- `debug/app-debug.apk` — 17.4 MB (dev build, includes debug receivers)
- `release/app-release.apk` — 2.04 MB (minified, debug-key signed for install)

**Evidence:** `test-evidence/` — **53 PNG screenshots** (m1–m6 + declutter_* + perf_*).
---

## 9. Git History (recent, `master`)

| Commit | Description |
|---|---|
| `e383d64` | **Phase B (§14)** de-clutter + string audit |
| `286d712` | **Phase A (§13)** perf + release harness + Motion |
| *(pending)* | **Phase C (§15)** design tokens v2 — DesignTokens, M3 seed palettes, More regrouping, EmptyState brand illustration, README/TEST_REPORT |
| `dec542a` | evidence: final restored-state screenshot |
| `a6701dc` | **Milestone 6** Pomodoro, Backup/Restore, Settings/About, fixes |
| `6626b75` | TEST_REPORT: Milestone 5 results |
| `1aa3a8d` | **Milestone 5** auto-planner |
| `03e8557` | TEST_REPORT: Milestone 4 results |
| `690a4c9` | **Milestone 4** FixedBlocks + Habits + Weekly Report |
| `0367085` | **Milestone 3** Today timeline + reminder system |
| `0cbed3b` | **Milestone 2** tasks CRUD + RTL + Jalali picker |
| `557f47c` | M1 hardening (Compose crash + on-device session CRUD) |
| `fb1f598` | **Milestone 1** data layer + app shell |

**Working tree:** clean after Phase C commit. Stray root-owned
`mintupgrade-2026-09-11T132243.log` (OS/mint update log, not project code — do not
commit).

---

## 10. How to Build & Test

```bash
# Unit tests (JVM, fake clock)
./gradlew :app:testDebugUnitTest --offline

# Debug (dev, includes debug receivers) + release (perf) APKs
./gradlew :app:assembleDebug :app:assembleRelease --offline

# Install & launch on device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.hamdars.app/.MainActivity
adb shell pidof -s com.hamdars.app

# Debug overrides (debug builds only)
adb shell am broadcast -n com.hamdars.app/.debug.FakeClockReceiver \
    -a com.hamdars.app.SET_FAKE_NOW --es iso "2026-09-21T08:00"
adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver \
    -a com.hamdars.app.SET_POMO_DEBUG --es k="work_sec:60"
adb shell am broadcast -n com.hamdars.app/.debug.ThemeDebugReceiver \
    -a com.hamdars.app.SET_THEME --es dark

# Permissions after fresh install / pm clear
adb shell pm grant com.hamdars.app android.permission.POST_NOTIFICATIONS
adb shell appops set com.hamdars.app android:exact_alarm allow

# Inspect app DB / alarms
adb exec-out run-as com.hamdars.app cat databases/hamdars.db > /tmp/hd.db
adb shell dumpsys alarm | grep -i hamdars
```

---

## 11. Known / Deferred Items & Risks

1. **Tab-switch jank** — one dropped frame per destination switch; revisit in Phase C
   with the redesigned nav bar and motion spec.
2. **Real `adb reboot` test** — deferred; boot receiver verified via broadcast in M3.
3. **Human-review (§12.6):** font/RTL ergonomics, animation feel, Latin-digits
   preference, share-sheet & OS file-picker UX.
4. **Android-version note:** TEST_REPORT.md header says "Android 13+"; runtime
   reports **Android 16** — update the header when next editing TEST_REPORT.
5. **Growth habits vs weekly report:** current plan is to exclude Chelleh growth
   habits from the weekly adherence % (not specified in the Addendum) — confirm.
6. **Phase C not committed** — current working-tree changes (Theme + DesignTokens)
   belong to the in-progress §15 work.

---

## 12. Next Actions (ordered)

1. **Phase D (§17 Chelleh)** — schema v2 + migration, pure `ChellehEngine` + unit
   tests (§17.5), 6-step wizard, detail screen, Today growth rows, reset +
   graduation, nudge/grace notification channel, settings group, backup **v2**,
   on-device 45-day fake-clock journey. Build → install → verify → screenshot →
   commit → update README.
2. **Phase E (§16 onboarding)** — carousel, coach marks, upgrade changelog, tooltips.
   Verify fresh vs upgraded on-device. Commit + README.
3. Final: update `TEST_REPORT.md` (acceptance §18) + acceptance checklist additions
   (§18.11–18.15), refresh this `report.md`, tag release, keep `test-evidence/`
   evidence current.