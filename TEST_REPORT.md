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

## Notes / learnings
- Implicit broadcasts to manifest receivers are blocked on targetSdk 26+;
  the fake-clock receiver must be addressed explicitly with `-n com.hamdars.app/.debug.FakeClockReceiver`.
- `dl.google.com` unreachable → Aliyun Maven mirrors configured (see README).
- Device has a "secure folder" user 150; installs target user 0 automatically.
