# HamDars — هم‌درس 📚

**A fully offline, single-user student planner for Android — built in Persian, for a Persian university life.**

HamDars (هم‌درس, *"study buddy"*) is a personal planner designed around the real
rhythm of an Iranian student's week: Saturday-first weeks, Jalali (Shamsi) dates,
24-hour times, Persian digits — and a deterministic auto-planner that carves
study blocks out of the gaps between your classes and daily commitments.

> 🇮🇷 UI is 100% Persian (RTL). Code, comments and this README are English.

---

## Screenshots

| Today (امروز) | Timetable (برنامه هفتگی) | Tasks (تسک‌ها) |
|:---:|:---:|:---:|
| ![Today](test-evidence/m5_today_real.png) | ![Timetable](test-evidence/m1_weekly_grid_1.png) | ![Tasks](test-evidence/m6_tasks_real.png) |

| Auto-plan | Pomodoro | Weekly report | Dark mode |
|:---:|:---:|:---:|:---:|
| ![Plan](test-evidence/m5_chunk_actions.png) | ![Pomodoro](test-evidence/m6_pomo_running.png) | ![Report](test-evidence/m4_report.png) | ![Dark](test-evidence/m6_dark_today.png) |

*(All screenshots are real captures from a physical Samsung Galaxy A54 via `adb`,
also used as regression evidence — see `test-evidence/` and `TEST_REPORT.md`.)*

---

## Why it's different

- **🎲 Deterministic auto-planner.** Splits tasks into 50-minute chunks,
  places them into free gaps between classes + fixed commitments, respects
  deadlines, an 80%-capacity buffer per day, and never stacks more than 2 chunks
  of the same task back-to-back. Everything it suggests stays editable:
  pin, move, resize, skip. The planner never calls AI — it stays the sole writer
  of plan chunks by construction.
- **⏳ Jalali-native, not Jalali-translated.** The whole domain works in the
  Iranian calendar (Saturday = day 0, Friday = weekend); Gregorian never leaks
  into the UI.
- **🔌 Offline-first.** No accounts, no server, no analytics. AI is **off by
  default** and the app is fully usable without it. The opt-in remote-AI mode is
  the only feature that uses the network (explicit endpoint + consent + encrypted
  on-device key); everything else never leaves the phone. Permissions:
  notifications, exact alarms, boot-completed, a foreground service for the
  timer, and `INTERNET` (remote-AI only).
- **🧪 Tested like it matters.** 116 JVM unit tests + a mandatory on-device test
  loop via ADB with a debug-only fake clock (`SET_FAKE_NOW`), so deadlines,
  overdue badges and reminder offsets are verified *without* touching the
  system clock.

## Feature tour

- **Today** — Jalali header, merged day timeline (classes + personal blocks +
  planned chunks), deadline countdown card («۳ روز مونده» / «امروز!» / red for
  overdue), habit checklist, one-tap plan generation.
- **Timetable** — weekly grid, course-colored blocks, distinct lab styling,
  overlap detection with a non-blocking warning, tap to edit / long-press to delete.
- **Tasks** — overdue-first sorting, course/type/status filter chips, priority
  indicators, Jalali date-time picker, inline Persian validation, plus a smart
  quick-add bar: type «فردا ساعت ۱۴ آزمون مدار دارم» → instant rule-based draft
  → optional AI refine → prefilled form (nothing auto-saved, ever).
- **Pomodoro** — foreground service with an ongoing countdown notification,
  survives app kill; each completed work session logs study minutes that feed
  the weekly report.
- **Weekly report** — study minutes per course, tasks completed/created/missed,
  habit adherence % and streaks. Simple, no vanity metrics.
- **Chelleh (چله)** — a 40-day *growth habit* engine: tiny daily «لقمه» (bites),
  quantity-based progress, quotas (≤7 special, ≤1 emergency per chelleh),
  missed-day reset with a grace window until noon, completion bonuses (the last
  +5 minutes auto-prefill), and a graduation cap when the target is reached.
- **Backup & restore** — full-DB JSON export (to Downloads + share sheet),
  schema-validated import with a preview summary, automatic safety export
  before any restore, and transactional replacement (abort = zero partial writes).
- **Onboarding** — welcome carousel, per-screen coach tours (replayable from
  More), and a "what's new" changelog sheet on upgrades.
- **Design system v2** — Material 3 with a single seed color (`#2D6A4F`),
  strict tokens (spacing 4–48, radius 12/16/28, Vazirmatn type scale),
  light + dark tonal schemes, and motion that respects the system
  "remove animations" accessibility setting.

---

## Tech stack

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose (Material 3), RTL-first |
| Min / target SDK | 26 (Android 8.0) / 34 |
| Database | Room (SQLite), schema versioned + exported JSON schemas, non-destructive migrations |
| DI | Hilt |
| Scheduling | `AlarmManager` (exact) + `WorkManager`-free — boot receiver re-arms everything |
| Notifications | 4 channels: deadlines, classes, pomodoro timer, daily summary |
| Calendar | Standard *jalaali* conversion, own lightweight implementation |
| Font | [Vazirmatn](https://github.com/rastikerdar/vazirmatn) (OFL) |
| Backup format | JSON (`version: 4`, transparent v1–v3 import; AI settings included, API key never) |

## Architecture

```
app/src/main/java/com/hamdars/app/
├── core/            # Pure Kotlin, no Android deps — fully unit-testable
│   ├── model/       #   enums & domain models
│   ├── time/        #   AppClock abstraction (the ONLY source of "now")
│   ├── jalali/      #   Jalali calendar conversion & formatting
│   ├── format/      #   Persian digits, countdown text, motion scaling
│   ├── plan/        #   AutoPlanner — the deterministic scheduling algorithm
│   ├── pomodoro/    #   PomodoroEngine — pure state machine
│   ├── report/      #   WeeklyReportBuilder
│   └── chelleh/     #   ChellehEngine — 40-day growth-habit rules
├── data/
│   ├── db/          # Room entities, DAOs, migrations (v1→v2→v3)
│   ├── repo/        # Repositories (settings, etc.)
│   └── onboarding/  # Onboarding state store
├── service/         # App-facing orchestration (TaskService, PlanService,
│                    #   ReminderScheduler, PomodoroService/Controller,
│                    #   ChellehService, BackupService)
├── receiver/        # ReminderReceiver + BootReceiver (survive reboot)
├── ui/              # Compose screens, ui/kit form components, theme tokens
└── di/              # Hilt modules
app/src/debug/       # Debug-only broadcast receivers (fake clock, theme,
                     #   restore, pomodoro, onboarding) — absent from release
```

**Design rules worth stealing:**

1. **`AppClock` is the single source of `now()`.** No class touches the system
   clock directly — that's what makes time-dependent behavior testable.
2. **Business rules live in `core/`** as pure Kotlin (planner, pomodoro,
   chelleh, reports). Services only orchestrate DB I/O; UI only renders state.
3. **Task creation goes through `TaskService.createTask(TaskDraft)`** — a
   deliberate seam so an on-device NLU parser (Persian quick-add) can be
   plugged in later without touching any UI.
4. **All scheduling flows through `ReminderScheduler`**; the boot receiver
   simply re-runs it, so reminders survive reboots by construction.

## AI assistant (opt-in, off by default)

```
UI (QuickAddBar, AiSettingsScreen)
 → ViewModel → AiAssistant.parseTaskDraft / refineWithAi   (the ONLY entry point)
 → AiRouter (mode delegation + withTimeout + never swallows cancel)
 → LOCAL (seam only — MediaPipe artifact unfetchable, see below)
  | REMOTE (OpenAI-compatible POST {baseUrl}/chat/completions, HttpURLConnection)
  | NONE (rule-based parser only)
 → TaskDraftParser (lenient JSON) → prefilled TaskFormDialog → user confirms
 → TaskService.createTask(TaskDraft)                        (the normal seam)
```

Rules: AI suggests, the user decides — nothing is ever auto-saved. Providers take
strings and return strings; they cannot touch Room, `AppClock`, or the planner.
Every shown draft is logged to `ai_suggestions` (PENDING → ACCEPTED with the
created task id / REJECTED / DISMISSED); `ai_history` keeps digests only.

| Decision | Choice |
|---|---|
| Default mode | `NONE` — AI UI hidden, app fully usable |
| Remote transport | `INTERNET` permission, user-configured endpoint only; `http://` allowed for Ollama-on-LAN with an in-app unencrypted warning (deliberate deviation from the old offline-only stance) |
| Consent | Versioned, checkbox-gated, enforced in the repository (unconsented `REMOTE` degrades to `NONE` on read *and* write) |
| API key | Android Keystore AES-256-GCM in `noBackupFilesDir`; never in Room, backups, or logs |
| Local model | Implemented (`tasks-genai:0.10.20`, lazy load, RAM/disk guards, SAF import) — awaiting a real `.task` file (see TEST_REPORT P5) |
| Models actually tested | Mock OpenAI server over `adb reverse` (ok + 401 on device); corrupt-file failure path on device; no real model run yet |

Adding a capability: extend `AiCapability`, add a `PromptTemplates` builder + parser,
call it from `AiAssistant`, register the suggestion status — no provider changes needed.

## Database schema (v3)

| Table | Purpose | Key columns |
|---|---|---|
| `courses` | Subjects | name, professor, color, credits, notes |
| `sessions` | Weekly class meetings | courseId†, dayOfWeek (0=Sat), start/endMinute, location, type |
| `tasks` | Deadlines | title, type, courseId, dueAt, priority, estimateMinutes, status, completedAt |
| `fixed_blocks` | Recurring personal commitments | name, dayMask, start/endMinute, kind |
| `habits` / `habit_checks` | Simple daily habits + check-offs | targetPerWeek / (habitId, date) |
| `plan_chunks` | Scheduled work blocks | date, startMinute, duration, taskId, source (AUTO/MANUAL), pinned, status |
| `study_logs` | Pomodoro/manual study minutes | date, courseId, taskId, minutes, source |
| `settings` | Single-row app config | dayStart/End, pomodoro lengths, reminder offsets, persianDigits, semester dates |
| `growth_habits` | Chelleh habits | name, unit, startValue, targetValue, stepValue, direction, targetPerDay |
| `chellehs` | 40-day journeys | habitId, startDate, status, currentStep, counters (special/emergency) |
| `daily_bites` | One bite per habit per day | habitId, date, delta, kind, valueAfter |

† `ON DELETE CASCADE`. Migrations `1→2→3` are non-destructive and the JSON
schemas are exported to `app/schemas/` for diffing.

## Build & install

```bash
./gradlew :app:assembleDebug     # debug APK (includes debug receivers)
./gradlew :app:assembleRelease   # minified release (R8), debug-signed for testing
./gradlew :app:testDebugUnitTest # 53 JVM unit tests

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.hamdars.app android.permission.POST_NOTIFICATIONS
adb shell appops set com.hamdars.app android:schedule_exact_alarm allow
```

First launch shows friendly empty states everywhere — no crash, no blank screens.

## Testing methodology

The project follows a strict **"nothing works until it ran on a device"** loop
(see `TEST_REPORT.md` for the full per-milestone matrix, and `test-evidence/`
for 76 screenshots).

- **Unit tests:** planner gap/buffer/pin rules, pomodoro engine, chelleh rules
  (incl. §17.5 scenarios), report builder, Jalali conversion, countdown text,
  motion scaling — all with a fake `AppClock`.
- **On-device (ADB):** every flow driven with `uiautomator` dumps → computed tap
  coordinates (RTL layouts shift!), crash scans via `logcat --pid`, DB asserts
  via `run-as` + pulled SQLite (WAL-aware), alarm/notification inspection via
  `dumpsys`.
- **Time-dependent tests** use the debug-only clock override instead of
  changing the system time (device is not rooted):

```bash
# Debug builds only — release ignores these entirely
adb shell am broadcast -a com.hamdars.app.SET_FAKE_NOW --es iso "2026-09-15T08:00"
adb shell am broadcast -a com.hamdars.app.CLEAR_FAKE_NOW
adb shell am broadcast -n com.hamdars.app/.debug.ThemeDebugReceiver -a com.hamdars.app.SET_THEME --es scheme dark
```

- **Backup round-trip** was verified byte-level: export → `pm clear` → restore
  → SQLite diff identical.

## Persian UI terminology (single source of truth)

| Persian | Meaning | Never use |
|---|---|---|
| ذخیره | Save | حفظ (Arabic) |
| انصراف | Cancel | إلغاء (Arabic) |
| حذف / ویرایش / افزودن | Delete / Edit / Add | — |
| بعدی / قبلی / رد کردن | Next / Previous / Skip | — |
| لقمه | One daily bite of a Chelleh | — |

### Vocabulary module (SPEC A)

| Persian | Meaning | Never use |
|---|---|---|
| واژگان | the module (More entry, section titles) | — |
| لغت / لغت‌ها | a single word, the plural | کلمه, واژه (both reserved: «گذرواژه» = passphrase) |
| دسته | a deck | دک, فلش‌کارت |
| کارت | a flashcard | فلش‌کارت, فلش کارت, کارت فلش |
| مرور | the review session / to review | ریویو, تکراری (that word belongs to «کارهای تکراری» = routines) |
| دوباره | the Again rating (q2) | مجدد, نکرده |
| سخت / خوب / آسان | the Hard / Good / Easy ratings (q3/q4/q5) | متوسط, عادی |
| مرور لغت | the 15-min daily block + the Today card title | — |
| جستجو | search (fields, sheets, toolbars) | سرچ, فیلتر |

The four rating labels are produced in exactly one place —
`previewText()` in `ui/screens/vocab/VocabReviewScreen.kt`, which also builds
the interval preview («خوب — ۶ روز»). Change them there or not at all.

A scripted audit (`tooling/audit_strings.py`) enforces Persian characters
(ی/ک, ZWNJ), rejects Arabic look-alikes (ي ك إ أ), bans the vocabulary
jargon listed above in user-facing string literals, asserts the rating labels
and the vocabulary terms are still present, and runs in CI-able mode.

## Status

- [x] M1 — data layer + app shell
- [x] M2 — timetable & courses
- [x] M3 — tasks & reminders
- [x] M4 — Today screen & notifications
- [x] M5 — auto-planner
- [x] M6 — pomodoro, reports, backup
- [x] Addendum v2: performance (release-build profiling), form de-clutter +
      string audit, Material 3 design tokens, Chelleh engine, onboarding
- [x] *Shipped (AI phase):* Persian quick-add via `TaskService.createTask(TaskDraft)`
      (rule-based always-on + optional AI refine), OpenAI-compatible remote backend
      with consent gate, encrypted key store, suggestion decision log, one-shot AI
      coach mark
- [ ] *Deliberately deferred:* on-device LLM (MediaPipe — artifact unfetchable, see
      TEST_REPORT), weekly-insight / goal-breakdown capabilities (v2),
      home-screen widget, multi-semester / sync (out of scope by design)

Design package canonical location: `docs/design/HamDars_Hashiynevis_Design_Package/`

## License & credits

- App code: personal project, all rights reserved by the owner.
- [Vazirmatn font](https://github.com/rastikerdar/vazirmatn) — SIL Open Font License.
- Jalali conversion follows the well-known *jalaali* algorithm.

---

<div align="center">
<sub>Built with ❤️ for one specific student — but the architecture welcomes you.</sub>
</div>
