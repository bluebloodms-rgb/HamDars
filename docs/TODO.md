# HamDars — Cold-Start Recovery TODO

> Repo is memory. Commit this file before execution. Push at end of every session.
> Standing rules: AppClock only source of now(); TaskService.createTask only creation path; AI/WebRemote never write DAOs directly; NEVER connectedAndroidTest / pm clear / uninstall until R0 data secured.

## R0 — SECURE THE PHONE FIRST (before repo work, before any build) — DONE 2026-09-25, see recovery/RECOVERY_NOTES.md
- [x] R0.1 `adb devices` verify RZCW405PT1B — SM-A546E, Android 16
- [x] R0.2 `pm path com.hamdars.app` -> `adb pull` APKs to `recovery/apk/` (45 MB)
- [x] R0.3 UI-automation backup export -> `recovery/backup/hamdars-backup-2026-09-25.json` (GOLD, v6, counts match DB)
- [x] R0.4 `run-as` probe OK (debuggable); pulled `databases/hamdars.db+wal`, `shared_prefs/`; `files/models/` EMPTY on device
- [x] R0.5 DB on host: schema v6, 23 tables incl. vocab_* => vocab SHIPPED; 2 courses / 4 sessions / 1 task / 2 decks
- [x] R0.6 `recovery/RECOVERY_NOTES.md` written
- [x] R0 gate: PASSED — uninstall/install/connectedTest unblocked after this commit

## R1 — Environment bootstrap — DONE 2026-09-25
- [x] R1.1 JDK17 ok (Temurin system), SDK cmdline+platform-tools ok, licenses accepted, ANDROID_HOME=/home/alireza/opt/android-sdk — see RECOVERY_NOTES.md. FIXED: gradle.properties java.home repointed to /home/alireza/opt/jdk17; installed platforms;android-34 via sdkmanager (network OK)
- [x] R1.2 Mirrors untouched (Aliyun/Tencent in settings.gradle.kts); Gradle distribution + platform-34 downloads succeeded — no improvisation needed

## R2 — Repo recovery (clone skipped per owner: work from ~/Desktop/HamDars/HamDars) — DONE 2026-09-25
- [x] R2.1 `git log --oneline -40`, HEAD was 433748b (2026-09-1x era, feat study-plan) clean + in sync with origin/master; +2 local recovery commits on top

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
