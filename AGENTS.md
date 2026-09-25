# AGENTS.md — HamDars working rules

## Memory
- The repo is the memory; chat is not. Every instruction list goes into
  `docs/TODO.md` and is COMMITTED before execution begins.
- END EVERY WORKING SESSION WITH A PUSH TO ORIGIN. Unpushed local work
  already died with a machine once — never repeat that.

## Domain invariants (non-negotiable)
- `AppClock` is the only source of now(). No `LocalDateTime.now()`,
  `System.currentTimeMillis()`, etc. outside it (sole exception:
  `PomodoroController` monotonic math via `SystemClock.elapsedRealtime()`).
- Task creation only via `TaskService.createTask`. AI/WebRemote never write
  DAOs directly — they go through services (`TaskService`, `PlanService`,
  `ChellehService`, `BackupService`, `AiAssistant`).
- Validation lives in services, never in ViewModels or the WebRemote layer.

## Device safety
- NEVER run `connectedAndroidTest`, `pm clear`, or `uninstall` until the
  owner's data is secured (ported JSON backup in `recovery/backup/` +
  `recovery/RECOVERY_NOTES.md` gate). `connectedAndroidTest` uninstalls the
  app and has wiped real data twice historically.
- Backup-before-destructive: `exportJson` first; import is replace-all
  inside one transaction, never partial.
- If anything blocks you or contradicts reality: stop and report a specific
  question. Never guess.

## Build / verify (offline-first; `--offline` once deps are cached)
- `./gradlew :app:testDebugUnitTest :app:assembleDebug --offline` (unit tests)
- `./gradlew :app:assembleRelease --offline` (R8)
- `python3 tooling/audit_strings.py` (exit 0 required — Arabic-letter /
  non-ZWNJ spellings ban, scans `app/src/main` + debug `*.kt/*.xml`)
- Install `adb install -r …`, start MainActivity, scan
  `adb logcat -d --pid=$(adb shell pidof -s com.hamdars.app)` for
  `FATAL|AndroidRuntime` (must be 0).
- Done-criteria per change: unit green + audit 0 + build(s) green + install +
  0 FATAL + touched surfaces re-verified on device + docs + commit + push.

## Conventions
- Persian-first RTL: `LocalLayoutDirection` forced RTL, `AutoMirrored` icons,
  Persian digits/dates via `PersianDigits`/`JalaliDate`, `toLatinDigits()`
  before parsing any user input. Plain Persian wording, no transliterated
  jargon in new surfaces.
- Day-of-week `0=Saturday..6=Friday` everywhere. Dates ISO
  (`yyyy-MM-dd`, datetimes `yyyy-MM-ddTHH:mm`).
- One commit per work item; update `docs/TODO.md` checkboxes as you go;
  screenshots to `test-evidence/`.
