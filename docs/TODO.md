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
- [x] R3.1 AGENTS.md recreated from standing rules, committed
- [x] R3.2 `./gradlew :app:testDebugUnitTest` — BUILD SUCCESSFUL, 163/163 green (repo holds 163 @Test; "234" figure unverified — recorded in RECOVERY_REPORT.md); `audit_strings.py` exit 0
- [ ] R3.3 New-keystore install flow: DEFERRED (version trap — gold JSON is backup v6, recovered importer is v5 and clean-rejects it per BackupService.kt:43-44,218-222; NO hand-edit, NO force). Keep OLD app installed until vocab/v6 rebuild; then uninstall -> install -> Import R0 JSON -> verify; warn owner Keystore passphrase/API key must be re-entered

## R4 — Gap analysis, then STOP — DONE 2026-09-25
- [x] R4.1 Diffed repo vs Situation list; phone DB ground truth used (v6 + vocab_* = vocab shipped; AI NONE; 2 courses/4 sessions/1 task/2 decks)
- [x] R4.2 `RECOVERY_REPORT.md` written (survived/missing/verdict); version-trap path recorded; this TODO updated from verdict. STOP after push — no re-implementation without owner specs.

## SPEC A — Vocabulary/SRS rebuild (lost module; phone DB is ground truth)
Ground truth (dumped 2026-09-25 from recovery DB): 3 tables match spec exactly;
phone `settings` ALSO has `vocabReminderTime INTEGER NOT NULL DEFAULT 1290`
(=21:30); deck/course/habit links are plain columns (NO FK constraints);
5 indexes (cards: deckId/due/unused+suspended; logs: cardId/reviewedAt).
Gold JSON decks omit null keys (Gson -> nulls); settings carries 1290.
Gson-Unsafe lesson: missing numeric fields import as 0 -> normalize like
courses importance/difficulty (BackupService.kt:176-186).
Sequencing: V1+V2 JVM-green + assemble (NO on-device install — old app stays
usable per version-trap decision); MigrationTest 5->6 WRITTEN in V1, EXECUTED
on device in V3 with the first v6-capable build + gold import.

- [x] A-V1 core: DONE 2026-09-25 (ac56e33) — entities + MIGRATION_5_6 + BackupService v6 + Sm2 + VocabService + 45 tests + MigrationTest written + 6.json; 208/208 green, audit 0
- [ ] A-V2 management UI: More->Vocabulary deck list + empty CTA, deck page
  (counters/search/add sheet/bulk textarea+preview/card mgmt); RTL screenshots;
  then same gates + commit
- [ ] A-V3 session + integrations: review session + Today card + vocab channel
  reminder (21:30, due>0, nothing-logged-today) + StudyLog/habit chip +
  FixedBlock button; FIRST on-device switch (uninstall/install/gold import,
  2 decks return; owner re-enters Keystore keys); SET_FAKE_NOW rollover +
  dumpsys alarm evidence; MigrationTest 5->6 executed; then commit
- [ ] A-V4 polish: leech badge+suggestion, deck stats (retention/streak/forecast),
  CSV export/import, FSRS note in TEST_REPORT, TERMINOLOGY update; then commit

## SPEC B — WebRemote hardening + user passphrase (lost feature; bug fix baked in)
Design FINAL per spec. Reuse FileApiKeyStore path (EncryptedSharedPreferences
"hamdars_ai_keys" pattern) for passphrase storage — new file
`PassphraseStore` in ai/settings or webremote package. Router stays pure-Kotlin
(JVM-testable): auth signal classification (success vs failed vs anonymous) drives
auto-stop + counters + lockout.

- [x] B1 Passphrase core (pure): normalize + codePointCount 4..32 + SHA-256(salt+UTF8) + isEqual verify; 12 tests green
- [x] B2 PassphraseStore via ApiKeyStore resilient path (EncryptedSharedPreferences "hamdars_webremote", own keys; fail-CLOSED sentinel); Hilt binding added
- [x] B3 Router auth v2: memory-only sessions + POST /api/login + 5-strike 60s lockout (login-only strikes; Bearer 401s never strike) + 429/Retry-After + 401/429 counters; SPA sessionStorage login form + 401-clear/429 handling; 19 router/auth tests green
- [x] B4 Auto-stop 30min (plain webremote prefs, default ON): watchdog + expiry stop + final notification + FGS remaining-minute text; signal-classification tests
- [ ] B5 Screen (passphrase set/change/clear, warnings, counters — WRITTEN, needs on-device) + on-device: force-stop + adb reboot survival of passphrase + AI key + screenshots — RIDES ON A-V3 DEVICE SWITCH
- [x] B6 REBUILD.md Threat Model section (§6.4) + SPA auth docs updated
## R5 — After owner confirmation only (SPEC A above supersedes the old V6 lines)
- [ ] P0 WebRemote passphrase persistance fail-closed fix + AI key force-stop/reboot verify
- [ ] 5 Battery: row EXISTS; needs status-mapping unit test + before/after screenshots
- [ ] 6 RemoteAiProvider 3xx Persian error + mock-301 test, keep no-follow policy (OPEN: no 3xx mapping, no test)
- [ ] 7 HANDOFF.md delete or one-line pointer to REBUILD.md
- [ ] 8 STATUS_FOR_REVIEW.md -> regenerable template (file absent; create)
- [ ] 9 ai_history: mechanism EXISTS (HISTORY_KEEP=100); needs dedicated prune-to-100 test OR documented reason in REBUILD.md
- [ ] 10 REBUILD.md additions (backup-compat matrix, WebRemote threat model, open decisions; dep table in §2.1 to verify)
- [ ] 11 Release build: debug receivers inert (dumpsys + broadcast no-op)
- [ ] Progress in plain text; screenshots to test-evidence/
