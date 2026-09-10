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

## Notes / learnings
- Implicit broadcasts to manifest receivers are blocked on targetSdk 26+;
  the fake-clock receiver must be addressed explicitly with `-n com.hamdars.app/.debug.FakeClockReceiver`.
- `dl.google.com` unreachable → Aliyun Maven mirrors configured (see README).
- Device has a "secure folder" user 150; installs target user 0 automatically.
