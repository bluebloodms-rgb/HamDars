# HamDars (هم‌درس) — Personal Student Planner for Android

A 100% offline, single-user planner for a bioelectric-engineering student in Iran.
Persian RTL UI, Jalali (Shamsi) calendar, weekly timetable, task management with
deadline reminders, a deterministic auto-planner, Pomodoro timer, weekly reports,
and JSON backup/restore.

## Tech stack

| Concern | Choice |
|---|---|
| Platform | Android, minSdk 26, targetSdk 34 |
| UI | Kotlin + Jetpack Compose (Material 3), full RTL, Vazirmatn font (OFL) |
| DI | Hilt 2.50 |
| Database | Room (SQLite), schema exported to `app/schemas/` |
| Time | `AppClock` abstraction — **no class calls system time directly** (see §Time testing) |
| Build | Gradle 8.5 wrapper, AGP 8.2.2, Kotlin 1.9.22 |

## Architecture

Single `:app` module, layered:

```
com.hamdars.app
├── core/            # Pure-Kotlin, UI-free logic (unit-testable)
│   ├── format/      # PersianDigits — digit conversion & 24h time formatting
│   ├── model/       # Shared enums (TaskType, PlanSource, ...)
│   └── time/        # AppClock abstraction + JalaliDate (jalaali-js port)
├── data/db/         # Room entities + DAOs (one file per aggregate)
├── di/              # Hilt modules
├── service/         # Application services (TaskService, later: PlannerService,
│                    #   ReminderScheduler, PomodoroService, BackupService)
├── ui/
│   ├── screens/     # One file per screen (+ shared EmptyState)
│   ├── theme/       # Colors, dark/light theme, Vazirmatn typography
│   └── HamdarsNavApp.kt  # 4-tab bottom navigation shell
└── debug/           # (debug builds only) FakeClockReceiver
```

**Data flow:** UI (Compose) → ViewModel (Hilt-injected) → DAO / Service → Room.
All list data flows through Room `Flow`s, so screens update automatically.

## Database schema (v1)

| Table | Key columns | Notes |
|---|---|---|
| `courses` | name, professor, color(hex), credits, notes | |
| `sessions` | courseId FK→courses CASCADE, dayOfWeek **0=Sat..6=Fri**, startMinute/endMinute (from midnight), type(LECTURE/LAB/TUTORIAL) | |
| `tasks` | title, type, courseId FK nullable, dueAt (ISO), priority, estimateMinutes, status, createdAt, completedAt | indexed on dueAt/status |
| `fixed_blocks` | name, dayMask (bit i = day i, 0=Sat), startMinute, endMinute, kind(SLEEP/MEAL/COMMUTE/OTHER) | recurring commitments |
| `habits` | name, targetPerWeek | |
| `habit_checks` | habitId FK CASCADE, date (ISO) | |
| `plan_chunks` | date, startMinute, durationMinutes, taskId FK SET_NULL, source(AUTO/MANUAL), pinned, status, atRisk | planner output |
| `study_logs` | date, courseId?, taskId?, minutes, source(POMODORO/MANUAL) | |
| `settings` | single row (id=1): dayStart/dayEnd, pomodoro durations, reminder offsets, persianDigits, semester dates | |

All dates/times are stored as ISO strings or minutes-from-midnight ints — the
data layer is locale-agnostic; only the UI formats to Persian/Jalali.

## Time & clock testing (critical)

Everything time-dependent goes through `AppClock`. Debug builds include a
receiver to override "now" — release builds never contain it:

```bash
adb shell am broadcast -n com.hamdars.app/.debug.FakeClockReceiver \
    -a com.hamdars.app.SET_FAKE_NOW --es iso "2025-09-21T08:00"
adb shell am broadcast -n com.hamdars.app/.debug.FakeClockReceiver \
    -a com.hamdars.app.CLEAR_FAKE_NOW
```

Note: the receiver must be addressed **explicitly** (`-n ...`) because implicit
broadcasts to manifest receivers are blocked since API 26.

## How to build & test

```bash
./gradlew assembleDebug                      # APK at app/build/outputs/apk/debug/
./gradlew testDebugUnitTest                  # JVM unit tests (Jalali conversion etc.)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Toolchain notes for this machine: JDK 17 is vendored in `tooling/` and wired via
`org.gradle.java.home`; the Android SDK lives at `~/android-sdk` (`local.properties`);
Google Maven is unreachable, so Aliyun mirrors are configured in
`settings.gradle.kts` (same setup as the user's other projects).

## Adding a new feature

1. **Schema change:** edit/add entity in `data/db/`, bump `HamdarsDatabase.version`,
   add a Migration (schemas are exported to `app/schemas/`), add DAO methods.
2. **Logic:** keep it pure-Kotlin in `core/` where possible (injected `AppClock`,
   no Android imports) so it stays unit-testable.
3. **Screen:** create `ui/screens/XxxScreen.kt` + ViewModel, add a route in
   `HamdarsNavApp.kt`, and always include a Persian `EmptyState(...)` for empty data.
4. **Task creation:** always go through `TaskService.createTask(TaskDraft)` — this
   is the hook where a Phase-2 NLU parser (on-device LLM or local Ollama) will plug in.

## Roadmap (milestones)

1. ✅ Data layer + app shell
2. ✅ Timetable & courses/sessions CRUD
3. ✅ Tasks CRUD + deadline reminders + boot receiver
4. ✅ Today timeline, habits, class reminders, daily summary
5. ✅ Deterministic auto-planner
6. ✅ Pomodoro (foreground service), weekly report, backup/restore

### Addendum v2 (§13-§17) status
- **Phase A — Performance (§13): ✅ done.** Perceived jank was the debug build;
  release (R8) holds 60fps (0.00% janky scroll, cold start 699ms). Today is a
  keyed LazyColumn; decorative tab crossfade removed; `core/format/Motion.kt`
  maps durations through the system animator scale (accessibility-safe).
  Numbers + residual issues: `TEST_REPORT.md` §Phase A.
- **Phase B — De-clutter & strings (§14): ✅ done.** Shared `ui/kit/FormKit.kt`
  (bottom-sheet forms, chips, steppers, «گزینه‌های بیشتر», inline validation +
  autofocus). Task/Session/Course/FixedBlock → bottom sheet; Habit stays a
  dialog (≤2 fields) with a stepper. `tooling/audit_strings.py` = 0 Arabic
  leaks; «تأیید» normalized to «تایید». Terminology table below.
- **Phase C — Design system v2 (§15): ✅ done.** Single-source design tokens
  (`ui/theme/DesignTokens.kt`): `Spacing` (4–48), `Radius` (12/16/28), `TypeScale`
  (Vazirmatn 400–700, line-height 1.6), `Elevation` 0–3, unified `Status` colors
  and a single `Brand.Seed` (student green #2D6A4F). `Theme.kt` derives the full
  M3 tonal light+dark role palettes from that seed and builds the typography on
  the type tokens. Shared components migrated on to tokens: More screen
  re-grouped into sections («درس‌ها و برنامه» / «تسک‌ها و گزارش» / «تنظیمات» /
  «درباره»), EmptyState upgraded to a brand-palette flat illustration (§15.5).
  Motion uses the system animator scale (`Motion.scaled`, §13.3/§15.3);
  tab switches stay instant per the §13.3 rule (drop any animation that cannot
  hold 60fps — verified, see TEST_REPORT). Launcher icon already flat/geometric
  on the brand seed. Light+dark on-device screenshots: `test-evidence/phaseC_*`.
  Numbers + residual: `TEST_REPORT.md` §Phase C.
- **Phase D — Chelleh 40-day engine (§17): ✅ done.** Room bumped to **v3** with
  non-destructive `MIGRATION_1_2` + `MIGRATION_2_3` (exported `1.json`/`2.json`/`3.json`)
  adding `growth_habits` / `chellehs` / `daily_bites`. Pure, clock-injected engine in
  `core/chelleh/ChellehEngine.kt` (rules R1–R10: quotas SPECIAL ≤ 7 & EMERGENCY ≤ 1,
  12:00 grace backfill as SMALL only, missed-day reset, 40-day completion with next-chelleh
  prefill, graduation capping at `finalValue`), DB orchestration in
  `service/ChellehService.kt`, wizard + detail screens, Today growth row, `CHANNEL_CHELLEH`
  nudge notification, backup format v2 with v1 import. 17 engine/wizard unit tests;
  nudge + suppression verified on-device through the fake clock. Details: `TEST_REPORT.md` §Phase D.
- **Phase E — Onboarding & guidance (§16): ✅ done.** `data/onboarding/OnboardingStore.kt`
  (Hilt-injected durable one-shot flags) + `ui/onboarding/`: 5-slide `WelcomeCarousel` with flat-drawn art,
  per-screen `CoachMarksOverlay` / `CoachGate` (2–4 Persian tips each, «رد کردن» → «بعدی» →
  «فهمیدم»), a `GuideScreen` replay hub, and the `WhatsNewSheet` upgrade changelog.
  `LaunchGateDecider` sends fresh installs to the carousel and existing installs to the
  changelog once per version. 6 gate/tour unit tests; every path driven on-device.
  Details + the four bugs found on-device: `TEST_REPORT.md` §Phase E.

- **Correction — `ui/ip` network strip removed:** an unrequested IP/country strip (calling
  `https://ipwho.is/`) slipped into the Phase D commit, violating PRD §0 (100% offline, no
  `INTERNET` permission). Fully removed: the whole `ui/ip/` package, its call site in
  `HamdarsNavApp.kt`, both manifest permissions, and its ProGuard keep-rule. Verified absent
  from source, manifest and both APKs. See `TEST_REPORT.md` §Phase E and `report.md` §11.6.
- **Correction — dead `androidx.work` dependency removed:** `work-runtime-ktx:2.9.0` was
  declared "for reminders rescheduling" but had **zero** references in `app/src`. It was the
  dependency that merged `ACCESS_NETWORK_STATE` into the manifest and added an
  `androidx.startup` `InitializationProvider` to every cold start. All scheduling actually
  uses `AlarmManager` + `ReminderScheduler`/`BootReceiver`. Removing it leaves the merged
  manifest with only notification / alarm / boot / FGS / wake-lock permissions.

## Persian UI terminology (§14.6 — single source of truth)
| Persian | Meaning | Notes |
|---|---|---|
| ذخیره | Save (primary button) | never «حفظ» |
| انصراف | Cancel (secondary button) | never «إلغاء» |
| حذف | Delete | destructive only, via ConfirmDialog |
| ویرایش | Edit | |
| افزودن | Add (Create) | action verb on new items |
| بعدی / قبلی | Next / Previous | wizards (Phase D/E) |
| رد کردن | Skip (pomodoro, coach-marks) | |
| تایید | Confirm | normalized (no hamza أ) |
| بازگشت | Back | |
| گزینه‌های بیشتر | More options (progressive disclosure) | |
| نیم‌فاصله (ZWNJ) in می‌/نمی/بی compounds | | «می‌خواهم» not «میخواهم» |
Digits: Persian by default (setting «ارقام فارسی»); times zero-padded ۰۷:۰۰

All milestones complete and verified on device (Samsung Galaxy A54,
SM-A546E, Android 16) — see `TEST_REPORT.md` and `test-evidence/`.
Debug build also ships harness receivers for on-device testing:
`SET_FAKE_NOW` / `CLEAR_FAKE_NOW` (fake clock), `SET_POMO_DEBUG` /
`CLEAR_POMO_DEBUG` (short pomodoro durations), `DEBUG_RESTORE` (scripted
restore), `SET_THEME` (force dark/light), and `RESET_ONBOARDING` /
`RESET_CHANGELOG` / `RESET_CAROUSEL` / `RESET_COACH` (re-arm the one-shot §16
gates without wiping the DB) — all debug-builds only.

Targeted debug broadcasts used for verification:

```
adb shell am broadcast -n com.hamdars.app/.debug.FakeClockReceiver      -a com.hamdars.app.SET_FAKE_NOW --es iso "2026-09-15T08:00"
adb shell am broadcast -n com.hamdars.app/.debug.OnboardingDebugReceiver -a com.hamdars.app.RESET_CHANGELOG
adb shell am broadcast -n com.hamdars.app/.debug.ThemeDebugReceiver      -a com.hamdars.app.SET_THEME --es "scheme dark"
```

## License

App code: private, single user. Vazirmatn font: SIL OFL 1.1.
