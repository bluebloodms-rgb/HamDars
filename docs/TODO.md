# HamDars — Cold-Start Recovery TODO

> Repo is memory. Commit this file before execution. Push at end of every session.
> Standing rules: AppClock only source of now(); TaskService.createTask only creation path; AI/WebRemote never write DAOs directly; NEVER connectedAndroidTest / pm clear / uninstall until R0 data secured.

## R0 — SECURE THE PHONE FIRST (before repo work, before any build)
- [ ] R0.1 `adb devices` verify RZCW405PT1B
- [ ] R0.2 `pm path com.hamdars.app` -> `adb pull` APKs to `recovery/apk/`
- [ ] R0.3 UI-automation backup export (uiautomator dump, derive taps fresh, More -> Backup -> Export) -> pull JSON to `recovery/backup/` (GOLD ARTIFACT)
- [ ] R0.4 `run-as` probe; if debuggable pull `databases/hamdars.db*` (ignore -shm), `shared_prefs/`, `files/models/` to `recovery/`
- [ ] R0.5 Open pulled DB on host: schema version + table list + row counts; record vocab_* presence
- [ ] R0.6 Write `recovery/RECOVERY_NOTES.md` (model, Android ver, versionCode/Name, DB evidence, env paths)
- [ ] R0 gate: data secured only after R0.3 (+ideally R0.4). No install/uninstall/clear/connectedTest before that.

## R1 — Environment bootstrap
- [ ] R1.1 Verify JDK17, SDK cmdline-tools + platform-tools, licenses, ANDROID_HOME; record exact paths in RECOVERY_NOTES.md
- [ ] R1.2 Keep Aliyun/Tencent mirrors in settings.gradle.kts; report blocked downloads, do not improvise

## R2 — Repo recovery (clone skipped per owner: work from ~/Desktop/HamDars/HamDars)
- [ ] R2.1 `git log --oneline -40`, record HEAD hash + date (known: 433748b)

## R3 — Verify recovered code
- [ ] R3.1 Recreate AGENTS.md from standing rules if missing, commit
- [ ] R3.2 `./gradlew :app:testDebugUnitTest` record vs 234 green
- [ ] R3.3 New-keystore install flow: uninstall old -> install new -> in-app Import R0 JSON -> on-screen verify; warn owner Keystore passphrase/API key must be re-entered

## R4 — Gap analysis, then STOP
- [ ] R4.1 Diff repo vs Situation feature list; use phone DB as ground truth for shipped features
- [ ] R4.2 Write RECOVERY_REPORT.md (survived/missing/verdict) + update this TODO from verdict, commit both, STOP, present report. No large re-implementation without owner specs.

## R5 — After owner confirmation only
- [ ] P0 WebRemote passphrase persistance fail-closed fix + AI key force-stop/reboot verify
- [ ] 5 Battery optimization row + deep-link + Samsung FA guidance + test + screenshots
- [ ] 6 RemoteAiProvider 3xx Persian error + mock-301 test, keep no-follow policy
- [ ] 7 HANDOFF.md delete or one-line pointer to REBUILD.md
- [ ] 8 STATUS_FOR_REVIEW.md -> regenerable template
- [ ] 9 ai_history prune-to-100 + test OR documented reason in REBUILD.md
- [ ] 10 REBUILD.md additions (dep table, backup-compat matrix, threat model, open decisions)
- [ ] 11 Release build: debug receivers inert (dumpsys + broadcast no-op)
- [ ] Progress in plain text; screenshots to test-evidence/
