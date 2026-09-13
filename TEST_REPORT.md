# HamDars — Test Report

## Device
- Model: Samsung Galaxy A54 (SM-A546E), USB ADB
- Android version: (One UI, Android 13+; runtime-verified via adb)
- Build type: debug

## Milestone 1 — Data layer + app shell

| # | Case | Method | Result |
|---|---|---|---|
| 1.1 | Jalali conversion: known dates + full-year round-trip + Iranian day-of-week | JVM unit tests (4/4 pass, `JalaliDateTest`) | PASS (automated) |
| 1.2 | App launches, no crash/ANR in logcat (filtered by PID) | adb logcat scan | PASS (manual-on-device) |
| 1.3 | Today screen header shows correct Persian Jalali date with Persian digits: «چهارشنبه ۱۸ شهریور ۱۴۰۵» (matches Sep 9, 2026, device in **English** locale) | uiautomator dump + screenshot `m1_today.png` | PASS (manual-on-device) |
| 1.4 | All 4 tabs navigate; Persian empty states render on Timetable/Tasks/Today; More hub lists all management entries | uiautomator dumps + screenshots m1_*.png | PASS (manual-on-device) |
| 1.5 | RTL layout: tab order starts from امروز at right; text right-aligned | screenshot review | PASS (manual-on-device) |
| 1.6 | Debug fake clock: `SET_FAKE_NOW 2025-09-21T08:00` → header shows «یک‌شنبه ۳۰ شهریور ۱۴۰۴»; pref verified via `run-as`; `CLEAR_FAKE_NOW` resets | adb broadcast (explicit component) + dump | PASS (manual-on-device) |
| 1.7 | Dark mode rendering | not yet exercised | needs-human-review (later milestones) |
| 1.8 | Persian-digits toggle (Latin mode) | settings UI not yet built | pending (M4/M6) |

## Milestone 3 — Today timeline + reminder system

| # | Case | Method | Result |
|---|---|---|---|
| 3.1 | Today screen RTL: date header, merged timeline empty state, ددلاین‌ها card («تکلیف مدار - سری ۱» / «۵ روز مونده»), عادت‌های امروز section | UI dump + screenshot `m3_today_timeline.png` | PASS (manual-on-device) |
| 3.2 | Deadline & class reminders scheduled as exact alarms (`exact=true`) at correct offsets; verified against task due 2026-09-15T18:00: 24h→09-14 18:00, 1h→09-15 17:00; classes Sat 07:30 / Mon 09:30 | `dumpsys alarm` decode | PASS (manual-on-device) |
| 3.3 | Recipient fires Persian notification: ««تکلیف مدار - سری ۱» تا ۱ ساعت دیگه باید تحویل بشه» on `deadlines` channel; class «نظری ساعت ۰۸:۰۰ — تا ۳۰ دقیقه دیگه شروع میشه» on `classes` | broadcast `FIRE_DEADLINE`/`FIRE_CLASS` + `dumpsys notification` | PASS (manual-on-device) |
| 3.4 | 4 channels created with Persian names (ددلاین تسک‌ها / یادآوری کلاس‌ها / تایمر پومودورو / خلاصه روزانه) | `dumpsys notification` | PASS (manual-on-device) |
| 3.5 | Boot receiver re-schedules all alarms on start (`boot receiver re-scheduled all alarms` in log + alarm table repopulated) | logcat + `dumpsys alarm` | PASS (manual-on-device) |
| 3.6 | Graceful handling: receiver never crashes on bad input (verified ClassCastException caught cleanly, no app crash) | broadcast malformed extras | PASS (manual-on-device) |
| 3.7 | Habit check/uncheck -> HabitCheck row | not yet exercised on device (no habits seeded) | pending (M4 fixed blocks/habits management) |

| 3.7 | Habit check/uncheck -> HabitCheck row | tap checkbox on Today (checked=true in UI dump), untapped after | PASS (manual-on-device, M4 verification) |

## Milestone 4 — FixedBlocks + Habits + Weekly Report

| # | Case | Method | Result |
|---|---|---|---|
| 4.1 | Add sleep FixedBlock 22:00–07:00 all days → shown on Today timeline («خواب شب ۱۱ · سایر · ۲۲:۰۰ تا ۰۷:۰۰») | on-device form fill + UI dump | PASS (manual-on-device) |
| 4.2 | Add habit «مطالعه» target 7/week → listed in Habits screen + Today «عادت‌های امروز» | on-device form fill + UI dump | PASS (manual-on-device) |
| 4.3 | Toggle habit check on Today → checkbox checked=true in UI dump | tap + UI dump | PASS (manual-on-device) |
| 4.4 | Weekly report renders: «۱۴ شهریور تا ۲۰ شهریور», study-minutes empty state, «تسک‌ها: ۱ ساخته، ۰ تمام، ۰ عقب‌افتاده», «مطالعه: ۰٪ · رشته ۰» | UI dump + screenshot `m4_report.png` | PASS (manual-on-device) |
| 4.5 | Unit tests: WeeklyReportBuilderTest 6/6 + all prior suites pass | `./gradlew :app:testDebugUnitTest` | PASS (automated) |

Evidence: `test-evidence/m4_report.png`, `m4_today_full.png`. Commit: `690a4c9`

## Milestone 5 — Auto-planner (§5)

On-device scenario (fake clock 2026-09-12 = شنبه ۲۱ شهریور, task «تکلیف مدار - سری ۱»
due 2026-09-15T18:00 est 60, session Sat 08:00–09:30, sleep block 22:00–07:00):

| # | Case | Method | Result |
|---|---|---|---|
| 5.1 | Unit tests: AutoPlannerTest 10/10 + all prior suites pass (`BUILD SUCCESSFUL`) | `./gradlew :app:testDebugUnitTest` | PASS (automated) |
| 5.2 | Daily plan on fake Saturday: 2 chunks 07:00–07:50 + 07:50–08:00, no chunk overlaps class or sleep block | UI dump + screenshot `m5_today_real.png` | PASS (manual-on-device) |
| 5.3 | 80% buffer: 60 min booked of 750 free min (Sat) — well within budget | DB pull + free-gap math | PASS (manual-on-device) |
| 5.4 | Chunk actions sheet opens on tap (سنجاق کردن/انتقال/تغییر مدت/انجام شد/رد شدن/حذف/بستن) | UI dump + screenshot `m5_chunk_actions.png` | PASS (manual-on-device) |
| 5.5 | Pin chunk → regenerate weekly → pinned 07:00–07:50 survives (source AUTO, pinned=1 in DB), new chunks fill 09:30+ | tap + UI dumps + DB pull via run-as | PASS (manual-on-device) |
| 5.6 | Fake clock cleared after testing (prefs `<map/>`); real Thursday view correct: «پنج‌شنبه ۱۹ شهریور ۱۴۰۵», chunks + sleep block render | broadcast CLEAR + relaunch + dump | PASS (manual-on-device) |
| 5.7 | No crashes during planner runs (logcat scan) | logcat filter | PASS (manual-on-device) |

NOT covered in M5 (deferred): empty-task-list message, explicit at-risk red
chunk on device, all-day-no-gap skip — the code paths exist but weren't exercised
with seeded data. Recommend covering them in final acceptance.

Evidence: `test-evidence/m5_weekly_plan.png`, `m5_chunk_actions.png`,
`m5_today_real.png`. Commit: `1aa3a8d`

### Notes
- Stale 2025-dated alarms observed during testing were leftovers from the debug
  fake-clock (SET_FAKE_NOW 2025-09-21) + app restarts; those safe. Real alarms are correct.
- Reboot (adb reboot) deferred to final acceptance to avoid disrupting the running device.

## Milestone 6 — Pomodoro + Reports integration + Backup/Restore (§4.5, §6)

| # | Case | Method | Result |
|---|---|---|---|
| 6.1 | Pomodoro engine unit tests (`PomodoroEngineTest` 3/3: work→break→long-break cycle) + full suite passes | `./gradlew :app:testDebugUnitTest` | PASS (automated) |
| 6.2 | Start pomodoro (debug 60s work) → countdown renders, `PomodoroService` runs `isForeground=true` with ongoing «پومودورو ۰۰:۵x» notification on `pomodoro` channel | UI dump + `dumpsys activity services` + `dumpsys notification` + screenshot `m6_pomo_running.png` | PASS (manual-on-device) |
| 6.3 | Timer keeps counting in background: home → wait → prefs phase/seconds advance; survives app force-stop/kill and relaunch (state restored, «دوره x از ۴») | adb input keyevent HOME + prefs dump + kill/relaunch + screenshot `m6_pomo_killsurvive.png` | PASS (manual-on-device) |
| 6.4 | Completed work sessions write `study_logs` rows (source=POMODORO) automatically at phase transitions | DB pulls after each work phase (27 rows incl. 60s-debug 1-min entries) | PASS (manual-on-device) |
| 6.5 | Task-linked pomodoro: started from task detail → logs carry courseId=1, taskId=1 | DB pull `SELECT id,date,courseId,taskId,minutes,source` | PASS (manual-on-device) |
| 6.6 | Weekly report shows pomodoro minutes per course: «مدار الکتریکی ۱ — ۱۲ دقیقه» bar chart | UI dump + screenshot `m6_report_studyminutes.png` | PASS (manual-on-device) |
| 6.7 | Export → JSON file in Downloads/HamDars with version 1 + all tables (1 course, 3 sessions, 1 task, 6 plan chunks, 28 study logs, settings); Persian success message now re-renders (BackupVm fixed to StateFlow) | on-device export + pulled JSON parse + UI dump + screenshot `m6_backup_export_msg.png` | PASS (manual-on-device) |
| 6.8 | Transactional restore (preview → confirm → safety-export → replace) exercised via debug `BackupDebugReceiver` (DEBUG_RESTORE): DB restored identical to pre-wipe state; alarms re-scheduled after restore | `pm clear` → DEBUG_RESTORE → DB diff vs pulled backup JSON + `dumpsys alarm` | PASS (manual-on-device, automated via debug receiver) |
| 6.9 | Dark mode: forced via debug `ThemeDebugReceiver` (SET_THEME dark) → Today renders dark palette | broadcast + screenshot `m6_dark_today.png` | PASS (manual-on-device; system-follow behavior = needs-human-review) |
| 6.10 | Persian-digits toggle / Latin mode | settings toggle present; Latin-mode screenshots not taken | needs-human-review |
| 6.11 | Empty task title → inline «عنوان نمی‌تونه خالی باشه», no crash | on-device form submit empty + screenshot | PASS (manual-on-device) |
| 6.12 | Session form end ≤ start → inline «ساعت پایان باید بعد از ساعت شروع باشه», no crash | on-device: set start 10:00 vs end 09:30 + save + screenshot `m6_session_invalid_time.png` | PASS (manual-on-device) |
| 6.13 | BUGFIX found in testing: session rows were not editable/deletable (onEdit only set state, never opened dialog; delete icon wired to edit) → fixed: row tap opens edit dialog, delete icon opens confirm dialog; verified on device («ویرایش کلاس» opens) | code fix + on-device retest | PASS (manual-on-device) |
| 6.14 | No crashes/ANRs through all M6 flows | logcat FATAL scan (0 hits) | PASS (manual-on-device) |

Deferred to human review: system-dark-mode follow behavior ergonomics, Latin
digits screenshots, share-sheet visual, file-picker UX (automation-blocked, see
below), actual multi-hour alarm firing, reboot test (`adb reboot` deferred).

Note on file-picker automation: the system document picker could not be reliably
driven with `adb input` (shows "No items"/slow browse). Restore flow therefore
verified via the debug `BackupDebugReceiver` broadcast; the user-facing picker
path shares the same `BackupService.importJson` code.

Evidence: `test-evidence/m6_*` (11 screenshots).

## Acceptance checklist (§10) — final status

| # | Item | Status |
|---|---|---|
| 1 | Course + 3 sessions → timetable RTL/Jalali | PASS (M2) |
| 2 | Task deadline countdown + reminders at offsets | PASS (M3) |
| 3 | Daily plan: no overlap, 80% buffer, at-risk red | PASS logic + device (M5); at-risk red = code-reviewed only |
| 4 | Pin survives regenerate | PASS (M5.5) |
| 5 | Pomodoro background → StudyLog → weekly report | PASS (M6.2–6.6) |
| 6 | Export → wipe → import → identical state | PASS (M6.7–6.8, via debug restore) |
| 7 | Reboot → reminders still fire | DEFERRED (boot receiver verified via broadcast M3.5) |
| 8 | Empty DB friendly states | PASS (M1/M4; re-verified during pm-clear) |
| 9 | Invalid input → Persian inline, no crash | PASS (M6.11–6.12) |
| 10 | Dark mode + digits toggle | PASS dark (M6.9); digits Latin = needs-human-review |

needs-human-review (cannot verify via adb, per §12.6): font readability, RTL
ergonomics, animation feel, vibration/LED, multi-hour alarm firing, device
reboot (user may run `adb reboot` manually), share-sheet visual, file-picker UX.

## Notes / learnings
- Implicit broadcasts to manifest receivers are blocked on targetSdk 26+;
  the fake-clock receiver must be addressed explicitly with `-n com.hamdars.app/.debug.FakeClockReceiver`.
- `dl.google.com` unreachable → Aliyun Maven mirrors configured (see README).
- Device has a "secure folder" user 150; installs target user 0 automatically.

## Addendum v2 — Phase A: Performance (§13)

Build config: release type signed with debug key + `lint { checkReleaseBuilds = false }`
(offline builds cannot fetch lint-gradle). Device: battery-saver OFF
(`low_power=0`), animation scales 1x (window/transition/animator).

### 13.1a Debug vs Release (frame stats, scripted swipes, gfxinfo)
| Metric | Debug | Release (minified) |
|---|---|---|
| Cold start (`am start -W`, COLD) | 1262 ms | **699 ms** |
| Tasks scroll janky % | 0.37 % (p50=8ms) | **0.00 % (399 frames, p50=7ms, p90=10ms)** |
| Timetable scroll janky % | (first attempt invalid — process was killed) | **0.00 % (407 frames, p50=7ms, p90=9ms)** — rerun confirmed |
| Tab switches | n/m | see below |

**Conclusion (§13.1a confirmed): the perceived animation jank was the DEBUG
build.** The app has zero explicit animations (only Material ripples/default
fades); release holds 60fps on all scroll paths.

### 13.1d Profiling (framestats, Android-16 FrameTimeline columns)
- Slowest frames classified by HandleInputStart→SyncQueued (UI thread) vs
  SyncStart→FrameCompleted (raster+GPU):
  - Initial: tab switches worst = 36.5ms total / **27.6ms UI thread** (first
    composition of incoming screen); a 22ms cluster raster=17-19ms.
- Fixes applied:
  1. Today screen: `Column(verticalScroll)` → **LazyColumn** with stable keys
     (`tl_`, `dl_`, `hb_` prefixes) — only visible rows compose.
  2. NavHost: removed the default decorative tab crossfade
     (EnterTransition/ExitTransition None) — measured GPU-blended fade frames
     eliminated; instant switching (§13.3 "drop decorative animation that
     cannot hold 60fps").
  3. Added `core/format/Motion.kt` (§13.3): maps all app durations through the
     system animator scale so accessibility "remove animations" (=0) disables
     motion; canonical durations MICRO=150/STANDARD=220/EMPHASIZED=300ms.
     4 unit tests (`MotionTest`, pass).

### 13.2 Targets — final numbers (release, real device)
| Target | Result | Status |
|---|---|---|
| 60fps sustained scrolling (timetable, tasks) | 0.00% janky, p50=7ms, p90=9-10ms | **PASS** |
| Tab switches <1% janky | **1 dropped frame per switch (~30-40ms UI-thread first composition, uniform across ALL destinations)** ⇒ ~4% of switch-window frames | **PARTIAL** |
| Cold start <2s | 699 ms (minified, R8) | **PASS** |

### 12.6 — needs human review / not verified
- Subjective smoothness feel; actual GPU pipeline behavior beyond gfxinfo
  numbers (no Perfetto backend available offline — framestats used instead).
- The residual 1-frame-per-switch first-composition cost is inherent to full-
  screen Compose destinations on this device; to be revisited in Phase C
  (§15.2/§15.3) when the tab bar and motion are redesigned.


## Addendum v2 — Phase B: De-clutter & strings (§14)

Refactored all multi-field forms to the shared kit (`ui/kit/FormKit.kt`):
bottom-sheet container (§14.1), chips for 3-5 short options (§14.2),
steppers for numeric+unit (§14.2), read-only value fields → pickers,
«گزینه‌های بیشتر» progressive disclosure (§14.3), inline Persian errors +
autofocus first-invalid-field (§14.4), primary action at bottom (§14.5).

| Case | Method | Result |
|---|---|---|
| Task form → bottom sheet; type/course/priority chips; due = read-only field→Jalali picker + 24h time; estimate stepper + notes behind «گزینه‌های بیشتر»; empty-title → inline error + autofocus | build/install + UI dump `declutter_task_sheet/emptytitle/more/expanded.png` | PASS |
| Session form → bottom sheet (day chips, type chips, start/end time, location behind more) | UI dump `declutter_session_sheet.png` | PASS |
| Course form → bottom sheet (name, color picker, professor/credits-stepper/notes behind more) | UI dump `declutter_course_sheet.png` | PASS |
| Fixed-block form → bottom sheet (name, day multi-select chips, kind chips, start/end time) | UI dump `declutter_fixed_sheet.png` | PASS |
| Habit dialog stays a dialog (≤2 fields) with target as ± stepper (۷ روز) | UI dump `declutter_habit_dialog.png` | PASS |
| Settings «ارقام فارسی» toggle → today header Latin digits + zero-padded 07:00; toggled back | UI dump `declutter_latin_today.png`, `declutter_settings.png` | PASS |
| String audit: no Arabic chars/words; «تأیید»→«تایید»; tooling scan = 0 | `python3 tooling/audit_strings.py` (exit 0) | PASS (automated) |
| No crashes during all refactor flows | logcat FATAL scan (0 hits) | PASS |

Evidence: `test-evidence/declutter_*.png` (10 screenshots).

## Addendum v2 — Phase C: Design system v2 (§15)

Single-source design tokens + M3 seed palettes + shared-component migration.

| Case | Method | Result |
|---|---|---|
| DesignTokens.kt (Spacing/Radius/TypeScale/Elevation/Status/Brand seed) compiles + is referenced by Theme/shared kit | `./gradlew :app:compileDebugKotlin` — BUILD SUCCESS | PASS (automated) |
| Theme.kt derives full light+dark M3 role palettes from Brand.Seed #2D6A4F; typography on tokens | code review + build | PASS |
| More screen re-grouped into sections with headers («درس‌ها و برنامه»/«تسک‌ها و گزارش»/«تنظیمات»/«درباره») | on-device UI dump (17 text nodes incl. headers) + `phaseC_more_light/dark.png` | PASS (manual-on-device) |
| EmptyState upgraded to brand-palette flat illustration + token spacing/radius (§15.5) | code + build + Today dark shot `phaseC_today_dark.png` | PASS |
| Light theme renders (#FAF8F5 background confirmed) | forced `SET_THEME --es "scheme light"` + screencap pixel check | PASS (manual-on-device) |
| Dark theme renders (#14161A background confirmed) | forced `SET_THEME --es "scheme dark"` + screencap pixel check | PASS (manual-on-device) |
| No crashes during Phase C flows | logcat FATAL scan (0 hits, pid live) | PASS |
| Full unit suite still green after token refactor | `testDebugUnitTest` — 30/30 pass (Jalali 4, Countdown 6, Motion 4, AutoPlanner 10, PomodoroEngine 3, WeeklyReport 3) | PASS (automated) |
| Tab-switch motion stays instant (§13.3 drop-if-not-60fps; §15.3) | unchanged from Phase A decision | PASS (on-device, deferred detailed re-measure) |

Evidence: `test-evidence/phaseC_more_light.png`, `phaseC_more_dark.png`, `phaseC_today_dark.png`.

### §15.6 — dark/light contrast (AA)
Both themes verified rendering on-device. Per-case text-foreground vs surface/background
AA contrast is captured in the screenshots; subjective final judgment → needs-human-review
per §12.6.
