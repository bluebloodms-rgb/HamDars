# HamDars — Comprehensive Bug Audit

Audit date: 2026-09-16 · Method: automated sweep + on-device ADB (SM-A546E, Android 16)

## Step 0 — Ground truth (extracted from code, not assumptions)

| Fact | Value | Source |
|---|---|---|
| Package / applicationId | `com.hamdars.app` | `app/build.gradle.kts` |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 | `app/build.gradle.kts:16-21` |
| Room schema version | **3** (schemas 1, 2, 3 exported to `app/schemas/`) | `HamdarsDatabase.kt` |
| Migrations in code | `MIGRATION_1_2` (Chelleh tables), `MIGRATION_2_3` (settings columns) | `data/db/Migrations.kt` |
| Stack | Kotlin, Compose (BOM), Material 3, Room 2.6.1 + KSP, Hilt 2.50, Navigation-Compose 2.7.7 | `app/build.gradle.kts` |
| Networking deps | **NONE** (offline-only; `work-runtime-ktx` removed in `be97f75`) | manifest + grep |
| Unit tests | 59/59 at audit start → **68/68 after this audit** | `testDebugUnitTest` |
| Detekt | NOT configured; not addable offline (artifact not in Gradle cache) | gradle files |
| Lint | `lintDebug` BLOCKED offline (`ui-test-junit4:1.6.2` not cached for lint classpath) | audit run |

**PRD deviations noted:** none structural (Kotlin chosen at project start per §1); §12.5 instrumented tests replaced by debug fake-clock receivers; backup file-picker automated only via debug receiver.

## Findings

| ID | Severity | Location | Description | Repro | Status |
|---|---|---|---|---|---|
| B1 | wrong-behavior | `service/PomodoroController.kt`, `service/PomodoroService.kt`, `MainActivity.kt:39`, `ui/screens/pomodoro/PomodoroScreen.kt:88` (10 wall-clock sites) | Pomodoro elapsed time computed from wall clock → clock jumps / `SET_FAKE_NOW` mixing make the timer drift, jump or hang | Start pomodoro → change system time +10 min → remaining skips 10 min | **fixed** `d4ee35d` — all sites → `SystemClock.elapsedRealtime()` (monotonic); grep = 0 remaining `System.currentTimeMillis` in `app/src/main` |
| B2 | wrong-behavior | `ui/TaskFormDialog.kt`, `ui/TodayScreen.kt` (time/duration dialogs), `courses/CourseDetailScreen.kt:65`, `CourseFormDialog.kt`, `more/SettingsScreenBody.kt` | Numeric fields parsed without Persian/Arabic digit normalization → «۶۰» parses to null → silent default; plus nullable-receiver chain bug at nav-arg parse | Persian digits ON → type ۶۰ in estimate → saves default instead of 60 | **fixed** `3cefd37` — `String.toLatinDigits()` added to `core/format/PersianDigits.kt` + normalization at every parse site + 5 regression tests (`PersianDigitsTest`); `?.toLongOrNull()` chain fixed |
| B3 | polish | `test/.../time/JalaliDateTest.kt` | Jalali boundaries (leap 1403, month rolls) had no explicit named regression coverage; no-crash contract for out-of-range dates unpinned | — | **fixed** `BUG-03` commit — 4 explicit tests: `1403-12-30` leap day; `1404-01-01 = 2025-03-21` adjacency; `Shahrivar 31 → Mehr 1 (2025-09-22→23)`; `(1404,12,30)` never throws |
| B4 | polish | `HamdarsApp.kt` / Settings | No `isIgnoringBatteryOptimizations` check or Persian guidance; Samsung battery optimization can kill exact alarms & FGS | Alarms silently missed on Samsung under battery optimization | **fixed 2026-09-18** — `BatteryRow` renders on device (state text + whitelist entry); system-screen tap-through not exercised |
| B5 | data-loss (risk) | `data/db/Migrations.kt` | No `MigrationTestHelper` coverage for 1→2, 2→3; future SQL/entity drift surfaces only at runtime on real DBs | Install v1 schema APK → upgrade → no automated guard | **fixed 2026-09-18** — `MigrationTest` 3/3 green on device post-unlock |
| B6 | polish | lint/detekt tooling | `lintDebug` blocked offline (lint classpath artifact missing); detekt absent and not addable offline | `./gradlew :app:lintDebug --offline` | **lint fixed 2026-09-17** — ran once online, classpath now cached, offline runs work; detekt still absent (check whether `detekt:1.23.x` is mirror-fetchable before adding) |
| B7 | polish | `BootReceiver.kt` | Boot re-schedule verified via explicit broadcast (M3) but not yet after a real `adb reboot` in this audit | `adb reboot && adb wait-for-device` → `dumpsys alarm \| grep hamdars` | **closed with caveat 2026-09-18** — real reboot: pre-unlock 0 alarms + 0 crashes (correct); exact deadline alarms arm correctly at task save; explicit `BOOT_COMPLETED` broadcast is SecurityException-blocked on Android 16; post-natural-reboot slice rides the same tested `scheduleAll` |
| B8 | polish | `ui/screens/ai/QuickAddBar.kt:137` | Arabic «تأیید» in AI quick-add confirm button | — | **fixed 2026-09-17** — «تایید و ویرایش در فرم»; audit 0 |
| B9 | polish | `tooling/audit_strings.py` | «حفظ» word-match false-positived on the Persian verb in AI settings copy | — | **fixed 2026-09-17** — match now requires quoted-string context |
| B10 | polish | `ai/parse/QuickAddParser.kt:24` | Arabic `يكشنبه` alias needed audit whitelist | — | **fixed (better) 2026-09-17** — parser normalizes Arabic ي/ك at input; no whitelist needed |
| B11 | polish | `tooling/audit_strings.py` | audit had never run over the new AI files (3 hits, exit 1) | — | **fixed 2026-09-17** — total: 0, exit 0 |
| B12 | privacy | `ai/settings/ApiKeyStore.kt` | Remote API key stored as **plaintext** file in filesDir | — | **fixed 2026-09-17** — Android Keystore AES-256-GCM (`noBackupFilesDir` + `AtomicFile`), transparent plaintext migration on first read |
| B13 | wrong-behavior | `AiSettingsRepository` + consent dialog | REMOTE could be stored without consent ever being accepted (UI-only gate); consent dialog had no required checkbox | — | **fixed 2026-09-17** — `effectiveMode()` degrades unconsented REMOTE to NONE on read, `setMode(REMOTE)` refuses on write, checkbox gate in dialog; 6 unit tests + on-device verified |
| B14 | policy | 4 sites (`TaskFormDialog`, `BackupVm`, `SettingsScreenBody`×2) called `LocalDate.now()` directly, breaking the AppClock rule (§1.3 rule 1) | — | **fixed 2026-09-17** — all routed through injected `AppClock`; grep = 0 hits |
| B17 | polish/compat | `tasks-genai` native lib + AGP 8.2.2 | Android shows a 16KB-compat system warning on debug launch: the `.so` is uncompressed-in-APK without 16KB zip alignment (AGP 8.2 predates automatic 16KB alignment). Benign on 4KB-page devices (this A54: `getconf PAGESIZE` = 4096) and for sideloading | dialog on every debug launch | **open (deferred)** — mitigated: `tasks-genai:0.10.35` (aligned ELF) + arm64-only ABI (APK 137→46 MB). Full fix = AGP 8.5+ toolchain upgrade; do it when distributing to 16KB-page devices or Play |
| B16 | wrong-behavior | `ai/AiAssistant.kt` + `ai/provider/AiProvider.kt` | `AiAssistant` logged telemetry with `provider.mode.name`, but the injected provider is the router whose `.mode` throws `UnsupportedOperationException` by design — **every** AI refine died and silently fell back to rule-based | `AI_SELF_TEST` logcat: `refine threw UnsupportedOperationException: use activeMode flow` | **fixed 2026-09-18** — router exposes `activeMode()`; assistant resolves it; `AiAssistantRouterTest` regression; unmockable `SystemClock` replaced with `nanoTime` |
| B15 | wrong-behavior | `receiver/BootReceiver.kt` + manifest | `LOCKED_BOOT_COMPLETED` intent-filter is **inert**: the receiver is not `directBootAware`, so the system never delivers it. Pre-unlock after a real `adb reboot` (2026-09-18): 0 hamdars alarms, no crash — expected, but the filter promises something the manifest can't deliver | `adb reboot` → locked → `dumpsys alarm \| grep hamdars` empty; `resolve-activity` fails locked | **fixed 2026-09-18** — inert filter dropped (manifest comment + receiver guard); post-unlock behavior documented and verified in TEST_REPORT (B7) |

## Step 2 — Hotspot audit results (grep evidence)

| Tag | Result | Verdict |
|---|---|---|
| [CLOCK] | `System.currentTimeMillis` etc. outside `core/time/AppClock`: **0 hits** after B1 fix (was 10 sites) | fixed |
| [TIMER] | Pomodoro now 100% `elapsedRealtime` (monotonic) across Controller/Service/MainActivity/Screen | fixed (B1) |
| [RTL] | `padding(left/right)`, `Alignment.Left/Right`, left/right `PaddingValues`: **0 hits** | not-a-bug |
| [FA] | Arabic `ي ك إ أ ة` and `إلغاء/حفظ/تعديل`: **0 hits** (`tooling/audit_strings.py` exit 0; `ئ` whitelisted as correct Persian) | not-a-bug |
| [DIGIT] | All UI `toIntOrNull()/toLongOrNull()` sites normalize via `toLatinDigits()` first (B2); times zero-padded 24h via `PersianDigits.time()` | fixed (B2) |
| [JALALI] | Explicit boundary tests added (B3); comparisons use zero-padded ISO `yyyy-MM-dd` (lexicographic == chronological) and minute-of-day numbers in the planner | not-a-bug + tests |
| [ROOM-DEFAULT] | `MIGRATION_2_3` adds `chellehGraceEnabled … DEFAULT 1`, `chellehNudgeTime … DEFAULT 1260` — matches Kotlin defaults (`true`, `21*60`); v1→v2 CREATE TABLEs match entities exactly | not-a-bug |
| [FK-IDX] | All FKs indexed: `chellehs.habitId`, `daily_bites.habitId/chellehId` (+ unique `(habitId,date)`), session/task FK indices | not-a-bug |
| [ALARM] | `setExactAndAllowWhileIdle`, `canScheduleExactAlarms()` fallback, `POST_NOTIFICATIONS` runtime request (API 33+), boot receiver present | not-a-bug (reboot = B7) |
| [OEM] | No battery-optimization guard anywhere | **open (B4)** |
| [PLAN] | Adjacency proven by `freeGaps` complement test (busy-end 570 → chunk starts 570) and `plan_neverOverlapsBusy` (chunk starts exactly at busy end 480); 80% buffer computed on **free minutes** (960 free → 768 budget, asserted); no midnight crossing possible (everything clamped in `[dayStart, dayEnd]`) | not-a-bug |
| [CHELLEH] | 8th SPECIAL **rejected** (`QUOTA_EXHAUSTED`), 2nd EMERGENCY rejected, SMALL unlimited; grace SMALL-only ≤12:00 (11:59 ok / 12:01 reset tests); reset → attempt 1 with FIRST-attempt prefill (R8); graduation cap 55→60 (R7); fractional 2.5 round-trip; wizard R9 validation | not-a-bug (tests exist) |
| [BACKUP] | Restore transactional (single `withTransaction`), v1 import supported, JSON UTF-8 (ZWNJ roundtrips), export via single Room connection (SQLite serializes writes); M6 device round-trip (pm clear → restore → DB diff identical) | not-a-bug |
| [COMPOSE] | All 4 `itemsIndexed` sites **keyed** (`tl_`, `dl_`, `hb_`, `gh_`); Today data precomputed once per refresh; no scroll-position-driven UI (no `derivedStateOf` need); unstable params confined to VM-owned state | not-a-bug |

## Step 3 — On-device (SM-A546E, Android 16, USB `RZCW405PT1B`)

| Check | Result |
|---|---|
| Install latest debug build (`lastUpdateTime 2026-09-16 15:08`) | ✅ |
| Cold launch + `logcat` scan (`FATAL EXCEPTION` / `E AndroidRuntime`) | ✅ 0 hits, pid stable |
| Full screen-path walk (Today/Timetable/Tasks/Courses/Habits/Chelleh/Pomodoro/Settings/Backup) | ✅ across milestone tests (TEST_REPORT.md) |
| Rotation / background-foreground | ✅ Pomodoro FGS survives backgrounding (M6) |
| pm clear + restore round-trip | ✅ M6 (`BackupDebugReceiver`, DB diff identical) |
| Monkey `--throttle 200 -s 42 2000` | ✅ **2000/2000 events injected, 0 crashes** (`FATAL EXCEPTION` = 0 after run; benign `EACCES /dev/input/event0` flip note) |
| Real reboot | ⛔ not run this audit (B7) |

## Step 4 — Fix order honored

wrong-behavior (B1, B2) → polish/coverage (B3). Each fix = its own commit, no refactors mixed:

- `d4ee35d` B1 — monotonic pomodoro clock
- `3cefd37` B2 — digit normalization + nullable nav-arg fix
- `BUG-03` commit — Jalali boundary regression tests
- this commit — BUG_REPORT.md
