# HamDars — Task List (2026-09-23)

The repo is the memory; chat is not. Work top-to-bottom, one commit per item,
updating the checkboxes here as you go.

- [x] ## P0 — WebRemote passphrase lost after process death
(SKIP ONLY IF VERIFIABLY DONE AND COMMITTED)
- [x] - Diagnose: capture and log the actual exception on the failing read path
  (debug log + TEST_REPORT). Suspects: MasterKey/AndroidKeyStore read failure
  after process death; the passphrase store swallowing read exceptions and
  returning null ("unset"); a fresh implementation not reusing the proven
  ApiKeyStore path (3-stage migration, survives restarts). Diff the two stores.
  → DISPROVED the Keystore hypothesis on device; real causes: stale UI status +
  a boolean that conflates unset/unreadable. Details in TEST_REPORT "P0".
- [x] - Preferred fix unless diagnosis says otherwise: route the passphrase through
  the SAME resilient storage path as ApiKeyStore. Reuse, don't reinvent.
  → Not needed: both already use the identical EncryptedSharedPreferences path,
  which was proven to survive force-stop + reboot.
- [x] - Also verify the AI API key across force-stop + reboot on this device — both
  use Keystore-backed storage; the AI key may have the same silent failure.
  → BLOCKED (owner decision): no key stored on the device; storing one requires
  accepting the remote-AI consent. Left untouched, reported as unverified.
- [x] - SECURITY REQUIREMENT (test + on-device check): a failed/unreadable store must
  FAIL CLOSED. If the passphrase hash cannot be read, WebRemote must refuse to
  start / reject all auth — NEVER behave as "no passphrase required". Simulate
  the failure and verify fail-closed behavior.
  → Done: typed Unreadable → refuse start + 503; on-device tampered-keyset test.
- [x] - Acceptance: passphrase survives force-stop and adb reboot; same for the AI
  key; fail-closed verified. One commit + TEST_REPORT update.

- [x] ## Item 5 — Battery optimization
Completion = all of:
1) [x] Settings screen: a live battery-optimization status row (excluded / not
   excluded) + a deep-link button to the battery settings + Samsung-specific
   Persian guidance (Samsung kills alarms for non-exempted apps; path:
   Settings > Battery > App battery usage > Unrestricted for HamDars).
   → Done; also fixed a silent no-op deep link on One UI (see TEST_REPORT).
2) [x] A unit test for the status-mapping logic (isIgnoringBatteryOptimizations ->
   status row + guidance visibility).
   → BatteryOptimizationTest 13/13.
3) [x] On-device evidence: the status row before and after un-restricting the app
   via the deep-link, screenshots in test-evidence/.
   → battery_before.png / battery_after.png (exemption applied via adb
   whitelist; deep-link fix verified through the real UI).

- [x] ## Item 6 — RemoteAiProvider 3xx
[x] Map 3xx responses to a clear Persian error («این آدرس منتقل می‌شود؛ آدرس نهایی
را وارد کن») + a mock-301 test. Keep the no-follow-redirects policy.
  → AiError.Redirected + Persian message; pure mapStatus(); 6/6 incl. a real
  loopback 301 asserting the Location target is never fetched.

- [x] ## Item 7 — HANDOFF.md
[x] Remove entirely, or reduce to a one-line pointer to REBUILD.md.
  → Reduced to a 3-line pointer. Code comments that cited "HANDOFF §5" now
  cite REBUILD.md's "Migration SQL" gotcha, so no dangling references remain.

- [x] ## Item 8 — STATUS_FOR_REVIEW.md template
[x] Convert into a regenerable template (sections: dependency table with exact
versions / summary / unverified items / open decisions needing human judgment).
The current content becomes the first generated instance.
  → tooling/gen_status.sh; §1-2 computed from repo+adb, §3-4 preserved; verified
  idempotent. Old hand-written content was already stale, so it was NOT carried
  over verbatim — the first generated instance replaces it.

- [x] ## Item 9 — ai_history
[x] Prune to the last 100 rows after insert + unit test — OR, if you find a
concrete reason to keep it unpruned, document that reason in REBUILD.md.
Decide and record.
  → Pruning already existed (HISTORY_KEEP=100 after every insert); added the
  missing test (AiHistoryRetentionTest 6/6) and recorded the reasoning in
  REBUILD.md §2.3 + TEST_REPORT.

- [x] ## Item 10 — REBUILD.md additions
[x] Dependency table with exact versions (AGP / Kotlin / Compose BOM / Room /
tasks-genai / JDK), the backup-compat matrix, the WebRemote threat model, and
an "open decisions needing human judgment" section.
  → §2.1 table completed (Compose BOM/Room/tasks-genai/coroutines/Gson/
  security-crypto rows), compat matrix already correct (§3.6), §6.4 extended
  with the P0 fail-closed store rule, new §7b "open decisions" with the five
  real calls. Stale hard-coded test counts now point at the generated §2.

- [x] ## Item 11 — Release build receiver check
[x] Install a release build once and verify none of the debug receivers
(AI_SELF_TEST / AI_SEED_MODEL / ...) are active in release (dumpsys + the
broadcast being a no-op).
  → Verified 3 ways: release APK manifest lists only BootReceiver/
  ReminderReceiver/ProfileInstallReceiver and 0 debug classes in dex; installed
  release has no DEBUGGABLE flag and resolves 0 receivers for all 12 debug
  actions; all 12 broadcasts are no-ops with 0 FATAL. Debug build reinstalled
  afterwards so the device is as found.

## Reconciliation 2026-09-25 (item 5a of the owner's follow-up)

The 12 delivered items vs the 9 rows this list started with — the two that
were already finished before this list existed, now stated explicitly so
TODO.md matches reality:

- **Reboot re-verification (alarm slice) — DONE, committed `a7d7c21`.** Seed
  task → `FIRE_DEADLINE` armed → `GET /api/backup` pulled → `adb reboot` →
  `BootReceiver` reschedule → fired exactly on time (device-06:23, observed
  06:22:32 host) → Persian deadline notification delivered
  (`test-evidence/reboot_shade.png`). Device left clean: seed task deleted,
  WebRemote server off. (An earlier attempt at 02:30 was unverifiable because
  logcat had rotated; that attempt is superseded, not relied on.)
- **Backup fixtures v1–v4 + import tests — DONE, committed `b195a55`.**
  `test-evidence/fixtures/backup_v{1,2,3,4}.json` + `BackupCompatTest`
  (androidTest) 4/4 green on device, matrix published in REBUILD §3.6.
  Neither is open, deferred, or missing.

## Follow-ups from the owner's 2026-09-25 review

- [x] P0(a): TEST_REPORT clarifies that "survives reinstall" = update-install
  (`adb install -r`); a true uninstall wipes Keystore storage by design, which
  is why the gold backup holds neither the passphrase nor the API key.
- [x] P0(b): the test passphrase was **cleared** from the device (not handed
  over) so the owner sets their own; the old value no longer authenticates.
- [x] `pretest_backup.sh` blind spot patched (row-count digest; missing /
  unreadable / changed / partial all trigger a restore; explicit
  "nothing to protect" when the snapshot is empty) + `selftest` covering
  intact / emptied / missing.
- [~] AI API key persistence: force-stop **PASS**, reboot **app-reported only**
  (device came back locked; `run-as` refused). **Cleanup of the test config is
  blocked on the owner unlocking the phone** — remote mode, consent and the
  throwaway key `test-key-123` are still on the device, pointing at a dead
  endpoint (mock stopped, `adb reverse` removed).
- [ ] AI API key persistence: complete the reboot round-trip + delete the
  throwaway key, reset consent, disable remote mode. **Needs one unlock.**

---

## Preserved history — the 2026-09-25 cold-start recovery TODO (remote lineage)

> Kept verbatim for the record. It documents R0-R4 and the SPEC A ground truth
> dumped from the phone DB. Its R3.3 deferral (gold JSON is v6, the recovered
> importer was v5) is **resolved by the 2026-09-25 lineage merge**: local's
> importer has been v6 since vocab V1, and INTEGRATION_REPORT.md §4 verifies
> local's schema against the phone DB field-by-field.

```markdown

--- verified against the phone DB, not assumed: local schema 6 fields,
# affinities, notNull flags, FKs (none on decks; CASCADE cards->decks,
# logs->cards) and all five index names match the recovered phone DB exactly.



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
- [x] R3.3 New-keystore install flow: RESOLVED 2026-09-25 by the lineage merge — gold JSON is backup v6, recovered importer is v5 and clean-rejects it per BackupService.kt:43-44,218-222; NO hand-edit, NO force). local's importer was already v6, so the gold JSON imports directly; restored on-device 2026-09-25 (see TEST_REPORT). Keystore passphrase/API key still never travel in a backup and must be re-entered after an uninstall.

## R4 — Gap analysis, then STOP — DONE 2026-09-25
- [x] R4.1 Diffed repo vs Situation list; phone DB ground truth used (v6 + vocab_* = vocab shipped; AI NONE; 2 courses/4 sessions/1 task/2 decks)
- [x] R4.2 `RECOVERY_REPORT.md` written (survived/missing/verdict); version-trap path recorded; this TODO updated from verdict. STOP after push — no re-implementation without owner specs.

## SPEC A — Vocabulary/SRS rebuild (lost module; phone DB is ground truth)
Canonical spec text: **`docs/specs/SPEC_A_vocab.md`** (filed verbatim
2026-09-26, Step 0 gate 3). Marked "superseded in part by shipped D4 work":
the local lineage shipped much of V2 and most of V3 in `4ce13e1` (2026-09-21)
before the spec text was filed. Execution is **GAP-ONLY** — shipped D4 UI
stands, do not restyle existing vocab screens.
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

Shipped by D4 (`4ce13e1`) — do NOT rebuild: More->«واژگان» + route `vocab`;
deck list w/ due+new counts, empty states, create/delete; review session
(flashcard, rotateY flip, 4 rating buttons w/ interval previews, progress,
end summary w/ again-count, per-string bidi); Again requeue; end-of-session
leech rewrite suggestion; Today card «مرور لغت» + multi-deck picker;
StudyLog(VOCAB) + one-tap habit chip + cards chip.
- [x] A-V1 core: DONE 2026-09-25 (ac56e23) — entities + MIGRATION_5_6 + BackupService v6 + Sm2 + VocabService + 45 tests + MigrationTest written + 6.json; 208/208 green, audit 0
- [x] A-V1.5 service-level test port: DONE 2026-09-26 — the superseded lineage's
  10-case `vocab/VocabServiceTest` (recovered from the merge's remote parent
  `ec89960`; `origin/master` has since fast-forwarded past it) ported onto
  local's `service/VocabService` API. New file
  `app/src/test/java/com/hamdars/app/service/VocabServiceTest.kt` +
  in-memory fakes for all five injected DAOs (no new dependency — no mocking
  lib is on the classpath). Covers: addCard validation/defaults, queue
  ordering+new cap, review cap, atomic grade (card+log in one txn), leech on
  8th lapse, suspend/unsuspend requeue, bulk single-statement insert +
  invalid-line reporting, Jalali leap Esfand-30 rollover, deck delete
  cascade, 10k-card queue perf. Adapted names only, no assertion weakened
  (two tightened). Fixture note: the perf deck's `dailyReviewLimit` is 10000
  not 1000 because local's `SrsQueue` truncates to the remaining review cap
  — the `5000 + 100` assertion is unchanged. **282/282 green** (272 + 10),
  assembleDebug OK, audit 0, clock grep 0.
- [x] G1 deck page: DONE 2026-09-26 — new `VocabDeckScreen.kt` + route
  `vocab/deck/{deckId}`. Counters (در انتظار امروز / جدید باقی‌مانده /
  مرورشده امروز) as COUNT queries so a 10k deck stays cheap; search; one
  LazyColumn (header+counters+search+rows scroll together, 60fps for V4.5);
  card rows swipe-to-delete (confirms) and tap-to-edit; suspend toggle;
  single-add sheet (front/back/example); bulk-add sheet (textarea +
  BulkParser auto-detect + preview table + invalid lines BY LINE NUMBER with
  the parser's Persian reason, one transaction on save); deck settings (name,
  daily caps, course link -> «بدون درس» in the weekly report, habit link ->
  the session-end chip). Entry = tap the card; the list's «شروع» button stays
  the explicit one-tap review shortcut. Service/DAO additions are read-only
  (`deckCounters`, `cardsInDeck`, `cardCount`, 3 COUNT queries) — VocabService
  is still the only writer. 283/283 green, audit 0, clock grep 0, debug +
  release build. Screenshots still owed (G2).
- [x] G2 V2 screenshots: DONE 2026-09-26 — `test-evidence/vocab/`:
  `v2_bulk_preview.png` (preview table + «خط ۶» invalid-line report),
  `v2_deck_page_dark.png`, `v2_deck_page_light.png`,
  `v3_today_card_after_fakeclock.png` («مرور لغت — ۱۹ کارت» after the
  fake-clock rollover).
- [~] G3 `vocab` channel + nightly reminder: CODE DONE 2026-09-26 — new
  `CHANNEL_VOCAB` (IMPORTANCE_DEFAULT, «مرور لغت»), `scheduleVocabReminder()`
  on the single self-rescheduling `BASE_VOCAB` daily code at
  `settings.vocabReminderTime` (default 1290 = 21:30), wired into
  `scheduleAll()` so boot / app-start / the 00:05 daily refresh all re-arm it;
  `ACTION_FIRE_VOCAB` registered in the manifest. The alarm is armed whenever
  at least one deck exists; the REAL gate runs at fire time in the receiver
  (due>0 AND no log today), because a user who pastes words at 22:00 must
  still be nudged that evening. The receiver re-schedules tomorrow FIRST, so a
  suppressed night never disarms the series. Two new DAO queries
  (`anyDueCount`, `logsCountSince`) + a test pinning the gate's semantics
  (overdue counts, future and suspended do not; one answer silences it;
  a due card stays due until graded). 284/284 green, audit 0, clock grep 0,
  debug + release build.
  **STILL OWED (needs the device):** dumpsys alarm evidence + SET_FAKE_NOW
  rollover + the suppressed cases on real hardware.
- [x] G4 Settings «واژگان» group: DONE 2026-09-26 — a «واژگان» section between
  the chelleh and semester groups: a `TimeRow` for «یادآوری شبانه مرور» and
  the «افزودن مرور روزانه به برنامه» button (HamButton, tonal). No other
  settings rows touched. `SettingsVm.save` already re-runs `scheduleAll()`, so
  changing the time re-arms the alarm for free; the button reflects
  `VocabService.hasReviewBlock()` so it reads «مرور روزانه در برنامه هست» and
  disables once added, and `ensureReviewBlock` stays idempotent by name.
  The block is now placed at the user's own reminder time (21:30 default) so
  the nightly nudge lands ON the planned block rather than 30 min away from it;
  `REVIEW_BLOCK_START` remains the fallback. It was never called before this
  change, so no shipped behaviour moved. Fixed blocks are `busy` input to
  AutoPlanner, which is what makes "the planner plans around it" true. A test
  covers idempotency, the day mask and both the default and a custom time.
  285/285 green, audit 0, clock grep 0, debug + release build.
- [x] V4.1 leech badge on card rows: DONE 2026-09-26 — a «نیاز به بازنویسی»
  badge (tertiary) on any row whose card `Sm2Scheduler.isLeech`, i.e. the same
  predicate and the same wording the end-of-session suggestion already uses,
  so the threshold is never re-derived in the UI. The end-of-session suggestion
  already shipped in D4. 288/288 green.
- [x] V4.2 deck stats: DONE 2026-09-26 — «ماندگاری ۳۰ روزه» / «روز پیاپی» /
  card count plus a 7-day «پیش‌بینی هفه» row of Jalali weekday columns on the
  deck page. Three grouped DAO queries; `streakFrom` is pure + AppClock-free and
  unit-tested separately. Retention is null (rendered «—») for an empty deck
  rather than a misleading 0%.
  **Two real bugs found and fixed by the tests, both would have shipped:**
  (1) the streak SQL bucketed on `reviewedAt / 86400000`, a UTC day, while the
  walk compares LOCAL epoch days — in any zone east of UTC (Iran +3:30) every
  evening answer lands in the previous day's bucket and the streak is always
  wrong. Now bucketed with SQLite `date(reviewedAt/1000,'unixepoch','localtime')`
  and parsed back to an epoch day in Kotlin.
  (2) the forecast filtered `dueEpochDay >= today`, so OVERDUE cards were absent
  from the whole next-7-days view until answered. Now clamped into today with
  `MAX(dueEpochDay, :fromEpochDay)`.
  288/288 green, audit 0, clock grep 0, debug + release build.
- [x] V4.3 deck CSV export/import: DONE 2026-09-26 — new pure `core/srs/
  VocabCsv.kt` (RFC 4180, CRLF, Persian header, UTF-8 **BOM** so Excel on
  Windows does not mojibake the Persian) + `VocabService.exportDeckCsv` /
  `importDeckCsv` + «خروجی CSV» / «ورودی CSV» on the deck page (export to
  Downloads/HamDars via the same MediaStore path as the JSON backup; import via
  the system file picker). Import reuses the single-transaction
  `addCards` insert and reports bad rows by line number, like bulk paste.
  **A deck CSV is a WORD LIST, not a state dump** — front/back/example only.
  Importing creates fresh cards with reset SRS state (like Anki's text export);
  the JSON backup remains the only state-exact round trip. Stated in the KDoc
  and covered by a test. 14 new tests (codec + service round-trip).
  The round-trip test caught a real encoder bug: `encodeField` appended an
  embedded quote instead of DOUBLING it, so any word containing `"` produced a
  corrupt file that silently lost the quotes. 302/302 green, audit 0, clock
  grep 0, debug + release build.
- [x] V4.4 FSRS evaluation note: DONE 2026-09-26 — appended to TEST_REPORT.md.
  No FSRS code (the spec locks SM-2 behind `SrsScheduler`). Assesses the case
  both ways: a language-course deck is the strong case FOR FSRS, but the state
  shape (ease/interval/reps/lapses) has no room for stability/difficulty, so it
  is a v6→v7 migration against data and a gold backup both pinned to v6; day
  granularity would also trade exact golden intervals for statistical retention
  tests. Recommends keeping SM-2 until (a) real review history exists,
  (b) an on-device simulation replays it through both algorithms, and (c) the
  owner says a deck feels mistuned — and records the concrete migration shape
  for that day.
- [x] V4.5 perf gate: **MEASURED 2026-09-27, NOT MET — RESOLVED 2026-10-07 (owner): hardware floor accepted, budget 150 ms.**
  `VocabQueuePerf10kTest` seeds 10,000 cards through the real DAO (file-backed
  DB, not in-memory) and times the real `VocabService.queueFor`: **~93-116ms
  avg vs a 50ms budget**, so the gate is committed *failing* rather than
  quietly redefined. Real defect found and fixed on the way: `queueFor`
  hydrated 10,000 whole card entities (front/back/example) to build a
  200-capped queue, and used `logsSince(...).size` — an unbounded fetch for a
  count. Now a 4-column projection, SQL `LIMIT` from the queue caps (build only
  takes a prefix, so it is equivalent), a `COUNT`, and full rows fetched only
  for the capped queue. Same-run proof: 58ms → 13ms for the due-query arm.
  140ms → ~100ms overall. What remains is six sequential Room round-trips at
  2-13ms each, independent of row count — no hotspot left to remove. Options
  (accept the hardware's floor / fewer statements + a covering index / short-
  lived cache) are laid out in TEST_REPORT for the owner.
  **Deck-page scroll profile at 10k: not done** — it would need 10k cards in
  the owner's live database, which the instrumented test deliberately avoids.
  Also fixed a pre-existing blocker: the androidTest source set did not compile
  (G4 changed `ReminderScheduler`/`VocabService` arities), so
  `connectedAndroidTest` could not have run at all.
  **RESOLVED 2026-10-07 — owner chose option (a): accept the hardware floor.**
  Budget raised to **150 ms asserted average** in
  `VocabQueuePerf10kTest` (renamed `…_withinBudget`), with the measured
  numbers and the stated trade-off (a 140 ms reversion would pass) in-code and
  in TEST_REPORT "Item 2 → DECIDED". Options (b) UNION ALL + covering index
  (forces a Room migration) and (c) queue cache were declined.
- [~] G5 golden on-device flow: DONE 2026-09-26 for the vocab loop — bulk paste
  (18/19, bad line reported as «خط ۶»), session «۱۱ کارت • ۲ دقیقه • ۱ دوباره»
  with Again re-queued, DB-verified logs/intervals/StudyLog(courseId NULL),
  fake-clock rollover to «یک‌شنبه ۵ مهر» with the Today card at 19 cards,
  one-tap habit chip → `habit_checks` row, `FIRE_VOCAB` armed at exactly 21:30
  and firing on the `vocab` channel, suppressed when already reviewed. Full
  detail + two defects found + one incident in TEST_REPORT.md.
  MigrationTest 5->6 / gold import were already executed at `8687b18`.
  **NOT re-run here: byte-identical backup/restore on device** (verified at
  `8687b18`; the incident restore was digest-verified) — see TEST_REPORT gaps.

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
```

## 2026-09-26 priority interrupt

- [x] **Item 0 — mandatory pre-work backup.** In-app export + direct DB pull into
  gitignored `recovery/`; host-verified non-trivial (24 rows: 6 courses,
  9 sessions, 2 tasks, 4 plan_chunks, 2 decks, 1 card, backup v6). Counts in
  TEST_REPORT. **A matching backup is due again at the end of this session.**
- [x] **Item 1 — BUG: AutoPlanner scheduled into the past.** Owner-reported and
  reproduced in live data (AUTO chunks at 07:00/07:45/08:35). Today's lower
  bound is now `max(dayStart, now + 5 min)`; later days unchanged; pinned
  MANUAL chunks still never moved. `AutoPlannerNowBoundTest` 14/14, two stale
  expectations corrected, 317/317 green. Verified on device at fake-now 15:00:
  earliest new chunk 16:30, manual 17:00 preserved. Audit of every other
  "today vs dayStart" site: only the planner was affected; `ReminderScheduler`
  already guarded all six triggers.
- [x] **Item 2 — local AI model (Qwen2.5-1.5B-Instruct, the proven .task).**
  Downloaded the exact recorded artifact (sha256 `8d867a7c…` verified, so no
  substitution and the model-specific budget guard still applies), installed
  through the app's own `AI_SEED_MODEL` path, row READY. Golden Persian refine
  succeeded under LOCAL: **43.3 s** (inside the 60 s budget), resident PSS
  **2.07 GB** from a 149 MB baseline (matches the ~2.2 GB recorded earlier),
  draft rendered and **not** auto-saved, prompt kept as a 64-char digest.
  Tokens/sec is not exposed by the engine — recorded as unmeasured, not
  guessed. Mode restored to «خاموش»/NONE with the model left installed.
- [x] **Item 0 step 4 — end-of-session backup.** Second in-app export + direct
  DB pull: **28 rows**, backup v6; both JSONs and both DB pulls are in the
  gitignored `recovery/`.
- [~] **Item 3 — vocab gap work (V2–V4): already shipped, one gate left.**
  Audited against `docs/specs/SPEC_A_vocab.md` rather than re-done: V2 (deck
  list/page/counters, bulk paste with per-line errors, per-string bidi) and V3
  (flashcard session, interval previews, Again requeue, end summary, Today card,
  StudyLog with «بدون درس», one-tap habit chip, 21:30 `FIRE_VOCAB` + suppression,
  Settings «واژگان» group + daily-review block = G4) all landed in `3c0c9c1` and
  the G5 golden on-device run; V4.1 leech badge, V4.2 deck stats, V4.3 CSV
  export/import with UTF-8 BOM, V4.4 FSRS evaluation note all landed
  (`fd13b34`, `d9a5f5f`, `bbe8479`). Nothing here was re-implemented.
  **Left: V4.5 perf gate only** — 10k *seeded* cards queue build < 50 ms
  through the real DAO/service (today's `VocabQueuePerfTest` builds synthetic
  lists, which is the V1 gate, not V4.5) plus a deck-page scroll profile at
  60 fps. Not started this session: it needs a `connectedAndroidTest` run, which
  uninstalls the app, so it deserves its own backup window and a seed path
  rather than being tacked onto a bug-fix session. This is the phase boundary.

## 2026-09-27 — Agentic AI, round 1 (scope locked by the owner)

The owner's brief was a 5-phase spec (A tool-calling / B chat+voice / C tools+memory /
D models+proxy+9Router / E integration). It was **re-scoped before any code** after
checking it against the actual codebase. Decisions, with the evidence that forced them:

- **Zero new dependencies.** `okhttp` and `kotlinx.serialization` are NOT in
  `~/.gradle/caches` (`com.squareup.okhttp3` and `okio` directories do not exist), so
  adding either breaks the `--offline` build AGENTS.md mandates; `dl.google.com` is
  unreachable from this box. They are also unnecessary: `RemoteAiProvider.kt:105`
  already speaks OpenAI-compatible POST on `HttpURLConnection`, and `java.net.Proxy`
  is in the JDK. `androidx.security:security-crypto:1.1.0-alpha06` is ALREADY a
  dependency (`app/build.gradle.kts:112`). The zero-dep choice is a documented project
  decision (`RemoteAiProvider.kt:18-24`, REBUILD §5.4), not an accident.
- **No Room migration, no `BACKUP_VERSION` bump.** C2's `ai_memory` table would take
  Room v6→v7 and the backup format v6→v7, while `STATUS_FOR_REVIEW.md` §4 says the
  owner's gold backup v6 is importable today and may be the only copy of their data.
  C2 deferred. D1/D2 were designed to need **no** schema change at all.
- **Chat is REMOTE-only; local stays single-shot.** The brief's "chat < 3s local"
  is unreachable: the proven on-device model measures **43.3 s** per turn at 2.07 GB
  resident (`docs/TODO.md` item 2) and the 0.5B candidate produced **0/20** valid JSON.
  So no local multi-turn work, and no risk to the 18/20 that the local path rests on.
- **Voice dropped.** Zero foundation (no `RECORD_AUDIO`, no `SpeechRecognizer`, no
  `RecognitionService` query anywhere), and Android's `SpeechRecognizer` streams audio
  to Google servers by default — a remote data path the existing consent dialog does
  not cover.
- **Chat UI blocked on a mockup.** AGENTS.md requires every screen captured next to its
  reference mockup with the RTL walk before polish; the design package has 17 mockups
  and none for AI/chat/settings. The owner will produce one.

### Work items, in commit order

- [x] **0.1** Commit this instruction list BEFORE any code (AGENTS.md: the repo is the
      memory, chat is not) — DONE as `751c1b2`, eight commits before the first line
      of production code.
- [x] **0.2** `fix(ai)`: enforce the `sendCourseNames` privacy toggle. DONE 2026-09-27
      (352/352 unit, audit 0, R8 green, 0 FATAL, device-verified — `ai_history` row
      `STUDY_ADVISOR/LOCAL/success/67263 ms`; 15-table row digest byte-identical).
      `AiSafetyPolicy.allowlistedCourseNames` (`ai/safety/AiSafetyPolicy.kt:30`) has
      **zero callers**, so course names reach the model unconditionally
      (`AiAssistant.kt:54`) while the consent dialog promises "course names if
      allowed" (REBUILD §5.3). Inject `AiSettingsRepository` into `AiAssistant`, route
      `refineWithAi` + `adviseStudy` through the policy, pin it with a new
      `AiSafetyPolicyTest` (toggle off ⇒ no course names in the prompt).
- [x] **0.3** `docs`: `STATUS_FOR_REVIEW.md` §4's "two lineages" item is **stale** —
      resolved by `2f67dd3`; `integration` is an ancestor of `master` and
      `origin/master == master` (0/0). Closed. **The regeneration then destroyed the
      design-phase-3 handover** at the bottom of the file: `render` writes with `>`
      and only ever emitted through §5, so hand-written content below it was
      silently overwritten (and it was numbered `## 5.`, colliding with the
      generated `## 5. Regenerating`). Fixed the script — a preserved
      `## 6. Session log`, placeholders that no longer double-print their header,
      and the missing header line on the new block — recovered the handover from
      git, and confirmed **idempotency** (run twice, zero diff). Second time this
      script has silently lost a section.
- [x] **A2** `feat(ai)`: `EnhancedPersianParser` — DONE 2026-09-27. 393/393 unit
      (+41), audit 0, R8 green, 0 FATAL, verified on device against the owner's
      real course list through a new `ENHANCED` line in `AI_SELF_TEST`
      (`test-evidence/ai/2026-09-27_enhanced_parser_on_device.log`); 15-table row
      digest byte-identical. Three bugs found and fixed: a null draft for
      request-word-only clauses, a verb surviving as a task title, and
      replacement order eating `«پس‌فردا»`. `EnhancedPersianParser` — pure Kotlin, JVM-testable, works with
      AI off. Wraps `QuickAddParser`, does not replace it. Multi-intent split on a
      space/ZWNJ-bounded standalone «و» / «،» that must NOT break «امروز»/«روز»/«هفته»;
      relative dates «آخر هفته»/«این هفته»/«هفته بعد»/«N جلسه»/«چله بعدی»; priority
      «کار ثانیه»→MEDIUM and «بعداً»→LOW; fuzzy course match against an injected
      `List<String>`. `toLatinDigits()` first; never throws, never empty, falls back to
      the whole sentence (the `QuickAddParser` contract).
- [x] **A1** `feat(ai)`: tool registry + executors in `ai/agent/` — DONE 2026-09-27.
      452/452 unit (+59), audit 0, R8 green, 0 FATAL, verified on device against
      real data (`tasks` stayed at 2; proposals only). Two-phase: `propose`
      performs nothing, `confirm` is the only mutation and is gated on still-PENDING
      so a double-tap cannot double-create. Reuses the shipped
      `ai_suggestions` lifecycle rather than adding a second confirmation system.
      Writes go through `TaskWriter`/`HabitChecker` seams the real services satisfy,
      declared on the AI side so `service/` never imports `ai/`. Three bugs found:
      the question marker `«کی »` matched inside «الکتریکی» so a whole class of
      sentences produced no task; the weekly report printed Gregorian dates while
      the screen showed Jalali; a course name was silently dropped instead of
      resolved to an id. `AiTool` enum,
      `ToolSpec` (Persian title/description + a `JsonObject` schema that is both the
      future model tool contract and a test-pinned parse contract), `AiQueryExecutor`
      (read-only; DAO reads are fine, `webremote/WebApi.kt` is the precedent),
      `AiActionExecutor` (service writes only), `AiNavigationEffect` (sealed, no
      injection). **No second confirmation system** — reuse the shipped
      `ai_suggestions` PENDING→ACCEPTED/REJECTED/DISMISSED lifecycle and "nothing is
      saved until the user confirms the form" (REBUILD §5.1). `START_VOCAB_SESSION` and
      `SET_POMODORO` are **navigation effects, not tools**: `VocabService.startSession`
      does not exist, and `PomodoroController` needs `Context` + `CoroutineScope` + a
      `schedule` lambda (`service/PomodoroController.kt:24,88`) so it cannot be headless.
      Persian results use «کار», never «تسک» (REBUILD §4.6).
- [x] **A3** `feat(ai)`: confirmation surface — DONE 2026-09-27. 470/470 unit
      (+18), audit 0, R8 green and the debug host absent from the release APK,
      0 FATAL. Rendered on device in all three variants; the six RTL/design
      elements are listed in the composable KDoc and were walked on device.
      Screenshots `test-evidence/ai/2026-09-27_confirm_{create,update,delete}.png`.
      Three bugs found by looking at the render: every screenshot was the same
      variant (onNewIntent, not onCreate), a field label that claimed Gregorian
      and leaked a wire format next to a Jalali value, and both dialog actions
      rendering green so the dialog had no emphasis. One found by a test:
      `JalaliDate` normalises out-of-range input, so a malformed date rendered as
      a confident wrong date. **Documented deviation:** there is still no dialog
      mockup, so the reference was the component gallery's field/button sections
      plus the app's existing M3 dialog shape — re-walk when the owner's mockup
      lands. `feat(ai)`: confirmation surface on `ConfirmDialog` + the `ui/kit/ham` kit —
      NOT the brief's raw `AlertDialog`/`ListItem`/`IconButton`, which bypass the design
      system phases 1-3 just shipped. Dialog state in a plain state holder so it is
      JVM-testable and the composable stays thin (the brief's `ChatScreenTest` is
      *instrumented*, so it cannot run in the `testDebugUnitTest` gate and would need a
      backup window). RTL walk vs `17-component-gallery.html` until the owner's mockup
      exists; the commit must NAME the RTL-prone elements checked.
- [x] **D2** `feat(ai)`: HTTP/SOCKS5 proxy, zero dep + zero migration — DONE
      2026-09-27. 505/505 unit (+35), audit 0, R8 green with both debug hosts
      absent from the release, 0 FATAL, rendered on device in all three variants.
      `java.net.Proxy` from the JDK covers HTTP and SOCKS5, so OkHttp was not
      needed; settings live in a new encrypted prefs file (`hamdars_ai_proxy`) and
      appear nowhere in the backup, so no Room migration and no BACKUP_VERSION bump.
      Routing proven with a real loopback socket and hit counts: no proxy reaches
      the endpoint with `Authorization` intact, a configured proxy means the
      endpoint is never reached, and a connect failure through one reports
      `AiError.Proxy`. **SOCKS5 credentials are refused on purpose** — Android has
      no per-connection SOCKS authenticator and `Authenticator` is JVM-global, so
      accepting them would leak the password to every socket in the process. HTTP
      auth needed a redesign: Android's `Authenticator` has no `getDefault` (checked
      against android-34), so set/restore-per-call is impossible; one authenticator
      is installed at process start and answers PROXY challenges only, asserted
      directly so the origin server can never receive the proxy password.
      `feat(ai)`: HTTP/SOCKS5 proxy, zero dep + zero migration.
      `ai/proxy/ProxyConfig.kt` is pure (`(type,host,port,user,pass) → java.net.Proxy?`,
      JVM-testable, no Android); `ai/settings/ProxyStore.kt` is a new
      `EncryptedSharedPreferences` file `hamdars_ai_proxy` (same AES256_SIV/AES256_GCM
      scheme as `FileApiKeyStore`), never logged and never in the backup JSON. Wire into
      `RemoteAiProvider.openConnection` and KEEP `instanceFollowRedirects = false` so
      `Authorization` cannot leak. **Stated limitation: SOCKS5 is credentials-less** —
      Android has no per-connection SOCKS authenticator and `java.net.Authenticator` is
      JVM-global; HTTP proxy gets basic auth via a scoped, synchronized set/restore.
      New `AiError.Proxy` + Persian entry in `AiSettingsViewModel.errorFa`.
- [x] **D1** `feat(ai)`: `/v1/models` fetch + model picker — DONE 2026-09-27.
      523/523 unit (+18), audit 0, R8 green with both debug hosts absent from the
      release, 0 FATAL, rendered on device in loaded/loading/failed, digest
      byte-identical. No new dependency (`CappedHttp` on the existing
      `HttpURLConnection` + Gson) and **no schema change** — the selected id goes
      into the existing `ai_remote_config.model`, and the fetched list is session
      state only, which is the honest reading of "model list persists".
      Extracted `CappedHttp` so the chat POST and the models GET share one response
      cap, one status map, one redirect policy and one proxy lookup (all 505
      pre-existing tests stayed green). **Bug caught by the tests:** reusing
      `RemoteAiProvider.normalizeUrl` for the models path sent every request to
      `/v1/chat/completions/models`, because that helper appends `chat/completions`
      when absent — exactly what the brief's own `baseUrl + "/models"` would have
      done to anyone who pasted the full chat URL. The picker is a `HamSheet`, not
      the brief's `AlertDialog { LazyColumn }`, which would have thrown inside
      `HamSheet`'s own `verticalScroll`. `HamSheet` gained an additive
      `saveLabel: String?` so a close-only sheet stops showing two buttons that both
      close.
      **Gap:** the owner's gateway is down, so a real `/v1/models` response shape is
      unverified; the wire behaviour is proven against a loopback server only. `ai/http/CappedHttp.kt`
      extracts the existing 1 MB `readCapped` guard (`RemoteAiProvider.kt:118-143`) for
      reuse. `ai/model/ModelFetcher.kt` + `ModelInfo.kt`: GET `{baseUrl}/models`,
      Bearer auth, same status map, `validateEndpoint`/`isInsecureHttp` reuse,
      proxy-aware. **No schema change** — the selected id already persists in
      `ai_remote_config.model`; the fetched list is session-memory only. **Stated
      deviation: acceptance criterion 3's "model list persists in settings" is read as
      satisfied by the selection persisting**, not by adding a cache table. UI is a
      picker *sheet* (`HamSheet` + `HamListRow`), not a `LazyColumn` inside an
      `AlertDialog`. Tests reuse the hand-rolled loopback `ServerSocket` pattern from
      `RemoteRedirectTest.kt:16-27` (MockWebServer unavailable; `com.sun.net.httpserver`
      is not on the unit-test classpath).
- [x] **R1** `docs`: close the round, regenerate status — DONE 2026-09-27. REBUILD.md
      §5.3/§5.4/§5.6 updated and §5.8 (agent layer) / §5.9 (proxy) / §5.10
      (models + CappedHttp) added, because the canonical spec otherwise
      contradicted the code. §7b gained the two new owner decisions (SOCKS5
      credentials, the chat surface). `gen_status.sh` re-run and confirmed
      idempotent. `dependencies` confirms okhttp/okio/serialization are absent
      from the classpath — the proof that this round added nothing.

### Deferred on purpose (not forgotten)

- [x] **B1** chat UI — DONE 2026-09-27, unblocked by the owner's mockup
      `18-chat.html`. 537/537 unit (+14), audit 0, R8 green with all three debug
      preview hosts absent, 0 FATAL, both mockup states rendered on device
      (`test-evidence/chat/`). Proposal is INLINE in the conversation, three
      buttons (انجام بده / ویرایش / بی‌خیال), thinking row, and LOCAL mode removes
      the input entirely. Room and backup format UNCHANGED at 6: the conversation
      is session-only because persisting it would break the `ai_history`
      digest-only invariant. **The A3 dialog was re-walked against the new
      reference and changed**: the mockup's `.action-actions` is a 3-column grid,
      so the primary is RIGHTMOST, which reverses REBUILD §4.6's older
      "primary LAST" rule for confirmations. §4.6 amended, `DECISIONS.md` §9
      records it. Three bugs found by comparing: a Latin `50` leaked into a chip,
      the local note used the mockup's long bubble sentence and wrapped (stranding
      the wifi icon), and the preview's LOCAL thread showed bubbles that were
      fiction. **B2 voice stays cancelled** by the owner's earlier decision.
- [ ] **C1 remainder** — only the tools A1 actually lands; see A1.
- [x] **C2** `ai_memory` — deferred to keep the backup format at v6 for the pending
      gold restore.
- [ ] **D3** 9Router routing — `AiRemoteConfig.retryMax` is ALREADY a dead column; real
      fallback chains need multiple endpoints+keys, which the single-row
      `ai_remote_config` cannot hold, so this is a schema change, not a code change.
- [ ] local multi-turn bench — only if the REMOTE-only chat decision is revisited.

### Verification gate (per work item, AGENTS.md done-criteria)

`./gradlew :app:testDebugUnitTest :app:assembleDebug --offline` →
`python3 tooling/audit_strings.py` exit 0 → AppClock grep →
`./gradlew :app:assembleRelease --offline` (R8) → `adb install -r` →
`adb logcat` for `FATAL|AndroidRuntime` = 0 → `uiautomator dump` before every tap →
`docs/TODO.md` + `TEST_REPORT.md` rows → one commit → push.
No `connectedAndroidTest`, no `pm clear`, no `uninstall` this round.

### Noted, deliberately not fixed in round 1

- `StudyAdvisor.buildContext` appends `totalMinutes7d` as a Latin digit while the
  `۷ روز` label around it is Persian. It is prompt text, never rendered, and changing
  it could shift on-device model output — so it was left alone and recorded instead
  (TEST_REPORT 0.2.16 area).
- The on-device 1.5B model **echoes the advisor context** instead of returning the
  3-5 Persian bullets `PromptTemplates.studyAdvisor()` asks for. Prompt and context
  are unchanged by round 1, so this is pre-existing model quality, consistent with
  the 18/20-JSON finding in `STATUS_FOR_REVIEW.md` §4.
- `STUDY_ADVISOR` measured **67.3 s** against the 90 s budget on device. Inside the
  contract but a thin margin, and the same class of number as the 43.3 s refine —
  more evidence for chat being REMOTE-only.

## 2026-09-27 — open deltas from mockup 19-ai-settings.html

`19-ai-settings.html` arrived in the same package and governs **D1/D2**, which
shipped earlier on 2026-09-27 against **no** reference. Not reworked in the chat
change (out of the ask) and recorded here so it is a to-do rather than a surprise.
The reference wants:

- **D1** a **search box** in the model list («جست‌وجوی مدل…») — noted-not-fixed
  when D1 shipped, now a concrete requirement.
- **D1** **radio** selection (`check_circle` / `radio_button_unchecked`) instead of
  tap-to-apply-and-close, so a model can be highlighted before it is applied.
- **D1** a **«تازه‌سازی فهرست»** action, and a **recommended-model** badge
  («سریع · پیشنهاد هم‌درس»).
- **D2** the proxy as a **sub-screen** (a summary row: «فعال» + host:port) rather
  than inline fields, with a **«آزمون اتصال»** test button.
- **Both** settings presented as a settings *list* (icon + title + subtitle +
  trailing chevron) rather than the current stacked card sections.

Each is a visual-treatment change, not a behaviour change; the underlying fetch,
proxy routing and persistence are already proven and unchanged.

- [x] **QuickAdd collapses a multi-clause sentence to one task (found on device 2026-09-27, NOT a parser bug).** Typing
  `گزارش کار ننوشتم و گزارش کار نرفتم و گزارش کار نخوندم و رفع جلوی مشکل شبکه` into the quick-add bar parses
  correctly — `EnhancedPersianParser` returns **4** CREATE_TASK intents, one per clause, with the right titles — but
  `QuickAddBar.kt` `DraftPreview` renders a single `TaskDraftResult.Parsed`, so the sheet shows one task and the user
  would confirm 1 of 4 and lose 3. The multi-intent list is only consumed by the AI/chat path. Owner decision needed:
  either show all drafts stacked, or route multi-clause input to the chat sheet. Deliberately NOT changed here —
  redesigning the quick-add confirmation is not a parser fix and guessing would be wrong.

- [ ] **Owner-owned verification left open, recorded not hidden (2026-09-27).** Two items need a real
  environment that this device does not have, and both stay in `STATUS_FOR_REVIEW.md` §3 until they are done:
  (a) a **real 407 proxy round trip** — the supported configuration is an unauthenticated proxy over a
  localhost tunnel, and authenticated SOCKS5 is explicitly out of scope; (b) a **real OpenAI-compatible
  `/v1/models` gateway** — proven against loopback only, and the owner has undertaken to test one. Also
  noted: `AiRemoteConfig.retryMax` is **reserved** (no reader yet) for future 9Router-style multi-endpoint
  routing and must not be deleted — see the comment on the field.

## Work plan — owner decisions 2026-09-27 (execution order 1 → 2 → 3)

Committed **before** execution begins, per the session rule that the repo is the memory.

- [x] **Phase 1 — AI-settings deltas against `19-ai-settings.html`.** This is the user-facing
  half of D1/D2; without it, model fetch and proxy are invisible. Deliver: **search box**
  in the model sheet, **radio selection**, **refresh action**, **recommended badge**,
  **proxy sub-screen with «آزمون اتصال»**, and the **settings-list layout** (setting
  groups of value-rows) instead of stacked cards. Mandatory **RTL walk** and a
  **side-by-side** against the mockup. «آزمون اتصال» must exercise the **full real path**
  — proxy **and** auth **and** a `max_tokens=5` request — and surface the Persian string
  from the existing `AiError` table on failure. **Empty and failed model-list states
  included.** Must not regress existing functionality (endpoint, key management, on-device
  model import, consent).
- [x] **Phase 2 — multi-clause QuickAdd as STACKED DRAFTS** (owner chose stacked, not chat
  routing). `DraftPreview` renders **all** parsed intents in one stacked card: a row each
  with title + course dot + due chip, each with a **checkbox, all checked by default**;
  unchecking greys the row. **One** confirm applies all checked drafts **in one
  transaction**; if any create fails the whole batch **rolls back** and shows the Persian
  error — never a silent partial success. Cap the stack at **4** with the Persian note
  «بیشتر از ۴ مورد؛ بقیه را جداگانه بگو». Tests: a 4-intent sentence → 4 rows → uncheck one
  → 3 created; an idempotent rollback test on failure; a single-clause sentence behaving
  **identically to today** (regression).
- [x] **Phase 3 — B17 16 KB page alignment, standalone maintenance.** AGP **8.2.2 → 8.5+**
  (and `tasks-genai` if required) so `.so` entries are 16 KB-page aligned; **verify every
  `.so` offset `%16384 == 0`** with `unzip -v`. Then a full regression: unit suite, both
  builds, on-device golden paths (**today walk, quick-add, vocab session, pomodoro
  start/RESET**), the scripted **tab-storm**, and a **fresh reinstall showing NO 16 KB
  dialog**. Bump `targetSdk` 34 → 35 **only if** AGP 8.5 requires it, with an
  edge-to-edge insets review and before/after screenshots. **One commit per step. If AGP
  8.5 breaks anything material (Compose compatibility, R8), STOP and report rather than
  pushing through.**

### Standing rules for all three phases
- One commit per step; push at session end; `git fetch` first and keep `master == origin/master`.
- `AppClock` remains the only source of `now()`; run the stray-`now()` grep before every commit.
- Services own validation, never the ViewModel or UI layer.
- Audit `python3 tooling/audit_strings.py` must exit 0 (Persian spelling, ZWNJ).
- Unit green + audit 0 + both builds green + install + 0 `FATAL|AndroidRuntime`.
- RTL checked **before** polish, naming the RTL-prone elements in each commit message.
- Room schema and `BACKUP_VERSION` stay **6** unless a change forces a migration.

- [ ] **The AI endpoint cannot be cleared from the UI (found 2026-09-27 while verifying Phase 1).**
  `saveEndpoint` rejects a blank model, so a wrong base URL can be *overwritten* but never
  *removed*. `ai_remote_config` was left holding the throwaway mock address
  `http://127.0.0.1:20128/v1` / `gemini-2.5-flash` from verification — inert, since AI mode
  is «روی دستگاه», and the row count is unchanged. Needs a «پاک کردن اتصال» affordance;
  deliberately not invented here.
- [ ] **The loopback cleartext fix is verified only at the platform layer (2026-09-27).**
  **Accepted as a device limitation** (owner, 2026-09-27): `adb reverse` carries no traffic
  on this device (`toybox nc` fails over both `127.0.0.1` and `::1`), so the model-fetch path
  stays *loopback-verified, device-unverified* in the unverified list. When the owner's real
  gateway is reachable over the phone's own network, they will run one real fetch and one
  «آزمون اتصال» themselves, which closes the loop. **Do not widen cleartext to the LAN to
  work around this** — LAN `http://` for a self-hosted Ollama is an explicitly rejected
  security tradeoff, documented in REBUILD §5.

## Design-package audit (2026-09-27)

`docs/design/DESIGN_PACKAGE_AUDIT.md` — full audit of the package before B-phase work.
**Verdict: implementable after named fixes; no owner round-trip to the design AI needed.**

- [x] **Reference PNG set generated** — `docs/design/reference/`, all 19 screens via the new
  `tooling/render_mockups.py`. Both themes per file. The AGENTS.md rule required this and the
  directory had been empty. A first hand-rolled attempt at a fixed window height silently
  cropped the vertically-stacked mockups (19-ai-settings lost its whole «رفتار» group), which is
  why the script renders tall and trims to content.
- [x] **GAP-1** recommended badge reads «پیشنهاد همیار», mockup says «پیشنهاد هم‌درس» — rename
  in `ModelHints` + its test. One word.
- [x] **GAP-2** the selected model row in the mockup carries two check marks (leading + trailing);
  shipped has one. Either add the trailing `check_circle` or record the simplification.
- [x] **GAP-3** no mockup exists for the **modal** confirmation surface (`AiActionConfirmation`);
  it inherits the chat action card's grid by assumption. Record a DECISIONS.md entry so the
  next reader knows it was decided.
- [x] **GAP-4** `BUILD_PROMPT.md` phase order lists chat #10 / AI settings #11; both already
  shipped. Annotate as superseded.
- [x] **GAP-5** `fontScale 130%` is mandated by DESIGN_SPEC §11 and has not been swept on these
  surfaces. Run it inside the B-phase per-screen loop.
- [x] **OWNER DECISION — which package copy is canonical: `docs/design/`.** The two copies were
  byte-identical (30 files each, both tracked: root in `d0eabde`, `docs/design/` in `35a5a79`).
  The root duplicate is **deleted**; `docs/design/HamDars_Hashiynevis_Design_Package/` is
  canonical, `README.md` names it, and every live reference (REBUILD §4.3, `Theme.kt`,
  `HamEmptyState.kt`, `TodayChrome.kt`, `DECISIONS.md`) now points at the new path. The
  historical `TEST_REPORT.md` entry is left as-written because it is a log of what happened.
- [x] **OWNER DECISION — Lottie: NO for now, zero-dep stands.** The Canvas celebrations ship and
  work. If a future owner review finds them cold, Lottie becomes a **properly-scoped dependency
  decision** (cache population, R8 surface, licensing) — never a drive-by. The deferral is
  recorded in `docs/design/DECISIONS.md` §12 so it is not re-litigated every session.
- [ ] **RTL walk is mandatory and the list is written down.** Per-screen RTL-prone elements are
  enumerated in the audit. The headline traps: chat user bubble must be `Alignment.TopStart` with
  `topStart` tail (NOT `TopEnd` — that is the physical left under forced RTL), FAB is
  `BottomEnd` (= physical left), `.margin-rule` is start-side, and progress rings fill
  right-to-left which `Canvas` does not inherit.

## B-phase close-out (2026-09-27/28)

All five work items done and pushed. Full evidence in TEST_REPORT.md.

- [x] **B-brief-1** chat screen vs `18-chat.html`. Two real fixes: the bubble **tail was on the
  BOTTOM** (mockup: `border-top-*-radius: 6px`, i.e. TOP at the bubble's own side) and the **mode
  chip wrapped at fontScale 130%** (`روی سرور` broke onto two lines, the pill grew into an oval).
  The audit's headline trap — user bubble at `Alignment.TopEnd` — was **not** present: the code
  expresses alignment as `Arrangement.Start`/`Arrangement.End`. Verified on device from the
  accessibility tree, not by eye.
- [x] **B-brief-2** GAP-1 badge wording now «پیشنهاد هم‌درس» (matches the reference verbatim,
  pinned by a literal test) and GAP-2 the selected row carries **both** marks: `check` leading
  (right) and `check_circle` trailing (left).
- [x] **B-brief-3** the modal confirmation inherits the chat grid, recorded in DECISIONS §13. Real
  defect found by building it against the gallery: **both confirmation surfaces were 44dp**, under
  the package's own 48dp minimum (`17-component-gallery.html` `.btn{height:48px}`, DESIGN_SPEC §9
  and §11). Now 48dp, measured on device as 126px @ 420dpi = exactly 48dp.
- [x] **B-brief-4** fontScale 130% sweep across all 5 tab roots (GAP-5), with
  `tooling/fontscale_sweep.py`. Two real fixes: More-screen rows measured **41.9dp** (now 58.3dp),
  and weekly class blocks got a 48dp height floor (defensive — recorded as **unproven**, no short
  class exists in the owner's timetable). The sweep itself produced **6 false positives** across
  three wrong measurement strategies; all 6 were settled by direct measurement and the tool now
  reports CANDIDATES rather than claiming a PASS it cannot justify.
- [x] **B-brief-5** regression: 606/606, both builds, 16 KB alignment, audit 0, all four golden
  paths, 60-transition tab-storm with 0 FATAL / 0 ANR, STATUS regenerated.
- [x] **OPEN (was) — a data incident I caused. Now closed by a system fix, 2026-09-29.**
  Two 25-minute `POMODORO` `study_logs` rows and one task were written into the owner's
  real data. The cleanup was done and the digest returned to baseline, but the *mechanism*
  was never reconstructed. **Fixed structurally rather than by discipline**:
  `core/pomodoro/StudyLogGate.kt` makes a DEBUG build **refuse** to write a row for a work
  phase that completes while the app is not in the foreground, and warn loudly. Release
  behaviour is unchanged. Proven on device in both directions (backgrounded → no row;
  foreground → row). `STUDYLOG_COUNT` now answers "did this process write anything?" in
  one command, so the incident can never again be reconstructed by pulling a database.
  AGENTS.md's timer rule is replaced to match. Evidence: TEST_REPORT "P0".

## Standing notes for whoever continues

- **Before saying "pushed", run `bash tooling/verify.sh`.** It asserts the deliverable
  tooling is *tracked* (not merely on disk), parses, and that the audit and unit gates are
  green. Three verification scripts were once cited as proof while `.gitignore` excluded
  them, so a fresh clone could not re-run a single claim.

- `docs/design/HamDars_Hashiynevis_Design_Package/` is the **only** design package; the root copy
  was deleted. The audit is `docs/design/DESIGN_PACKAGE_AUDIT.md`, the reference PNGs are
  `docs/design/reference/` (regenerate with `tooling/render_mockups.py`).
- B-phase chat references exist and were implemented once (B1, `f154402`); the B-phase brief was a
  verification pass, and its findings are in TEST_REPORT rather than in new screens.
- **The mockup is a device, not a screenshot**: two preview activities ignore `am start` extras
  unless the process is stopped first, and Persian text needs `ADB_INPUT_B64` with
  `com.android.adbkeyboard` set. Getting either wrong produces a confident wrong result.

## Phase 4 — Visual Gate (2026-10-14)

Instruction list committed BEFORE execution begins (AGENTS.md: the repo is the
memory; chat is not). Entrance criteria: Phase 3 deliverables
(INFORMATION_ARCHITECTURE.md, USER_FLOWS.md, UX_CONTRACT.md, UX_DECISIONS.md)
exist and are grounded in the audited design package.

### Acceptance criteria — Phase 4 done when ALL hold

1. `docs/04-visual/` exists with 5 deliverables:
   - **VISUAL_DESIGN.md** — overall visual design specification (direction, mood, color philosophy, motion, accessibility)
   - **DESIGN_SYSTEM.md** — design system tokens (color, type, spacing, shape, elevation, motion) + component state specs
   - **SCREEN_INVENTORY.md** — screen inventory mapping every Phase 3 screen to its mockup reference, component breakdown, and visual acceptance criteria
   - **DOMAIN_ACCENTS.md** — domain accent palette (Study=primary, Personal=tertiary, Work=new slate-indigo) with WCAG AA/AAA verification tables
   - **TLDRAW_BOARD.md** — tldraw board reference (board ID, URL, export path) for the visual design system board
2. Domain accents are the **only new palette work** — no changes to the core HamDarsTheme color scheme from DESIGN_SPEC.md; accents are additive extensions applied via domain-aware surfaces
3. All 5 deliverables reference the audited design package at `docs/design/HamDars_Hashiynevis_Design_Package/` and its reference PNGs at `docs/design/reference/`
4. `DECISIONS.md` updated with any new visual design decisions
5. `FEEDBACK_LOG.md` updated with Phase 4 exit review entry
6. `bash tooling/verify.sh` exits 0
7. Gates green: unit + audit 0 + both builds + install + 0 FATAL + AppClock grep; commit + push

### Work items, in commit order

- [x] **4.0** Commit this instruction list — DONE as this commit.
- [x] **4.1** Author `docs/04-visual/VISUAL_DESIGN.md`
- [x] **4.2** Author `docs/04-visual/DESIGN_SYSTEM.md`
- [x] **4.3** Author `docs/04-visual/SCREEN_INVENTORY.md`
- [x] **4.4** Author `docs/04-visual/DOMAIN_ACCENTS.md`
- [x] **4.5** Create tldraw board via MCP for the visual design system; export and record in TLDRAW_BOARD.md
- [x] **4.6** Update `DECISIONS.md` with any Phase 4 visual decisions
- [x] **4.7** Update `FEEDBACK_LOG.md` with Phase 4 exit review entry
- [x] **4.8** Run `bash tooling/verify.sh`; confirm PASS
- [x] **4.9** Commit: `docs(visual): establish phase 4 visual design, design system, and screen inventory`

---

## Live API connection test (2026-09-29)
- [x] Read the live device config (endpoint/model/mode/proxy) — key never read or printed
- [x] Classify: **3B+3C** (app tested the SAVED endpoint, blank endpoint reported as `Network`)
- [x] Fix: `ProbeOutcome` names the failing step; blank → `NotConfigured`; new `AiError.Tls`
- [x] Both affordances probe the **typed** endpoint and model
- [x] Verified on device: blank endpoint now says «نشانی سرویس وارد نشده…» not «خطای شبکه»
- [x] Unit 617/617, audit 0, release build, 16 KB aligned, 0 FATAL, owner data unchanged
- [x] **DONE 2026-09-29:** the owner supplied the endpoint; `https://opencode.ai/zen/v1`
  and a model are saved in `ai_remote_config`, and «دریافت فهرست مدل‌ها» loads real
  models from the live gateway. Superseded by the second-pass section below, which
  is the current state.

## Live gateway `https://opencode.ai/zen/v1` (2026-09-29, second pass)
- [x] Host shape confirmed: `/models` 200 (public, 83 models), `/chat/completions` 401 with a bad key
- [x] **Fixed:** `ModelFetcher.fetch` ran its socket on the main thread -> `NetworkOnMainThreadException` -> «خطای شبکه». «دریافت فهرست مدل‌ها» could never have worked
- [x] **Fixed:** a blank model was reported as «نشانی پایه خالی است», blaming the field the user had filled correctly
- [x] **Fixed:** the fetch-time cap deleted 23 of 83 models alphabetically (every `-free` model, `gpt-5.5`). Cap is now render-only; search covers all
- [x] `CappedHttp.failure` now splits TLS and DNS out of «خطای شبکه»
- [x] Verified on device: 46 models load and render; a model can be picked and saved
- [x] Thread-hop guard proven to fail without the fix; `ModelVisibilityTest` pins all 83 ids
- [x] Unit 629/629, audit 0, release build, 16 KB aligned, 0 FATAL, owner data unchanged
- [ ] **OWNER: the stored key is rejected — the gateway answers 401 «Invalid API key».** Replace it in «کلید API» and tap «ذخیره کلید»; a real chat reply is impossible until then
- [ ] Then: a real «آزمون اتصال» success and one real chat reply
- [ ] Note: the gateway's own edge returns 46 models to the device vs 83 to the host (Cloudflare variance) — `gpt-5.5` may be absent from the device's list but can still be typed

## Machine-switch sweep (2026-09-29, pre-retirement)
- [x] `tooling/mock_openai.py` was cited as proof but **untracked** — a 4th instance of the bug commit `857079b` fixed for three others. Un-ignored and tracked
- [x] `tooling/webremote/playground.html` explicitly gitignored (REBUILD.md §6.3 calls it a throwaway mock, "do not ship")
- [x] REBUILD.md dependency table corrected: AGP 8.2.2 -> **8.5.2**, wrapper 8.5 -> **8.7**, and B17 marked CLOSED (it was still listed as open)
- [x] `STATUS_FOR_REVIEW.md` regenerated via `tooling/gen_status.sh --self-check` (PASS)
- [x] Secrets sweep over full history: no `oc_sk_`, `sk-*`, `ghp_`, `github_pat`, or private keys. The 3 regex hits are the Kotlin signature `apiKey: String`; 1 `Authorization: Bearer` hit is the literal `secret-key` in a REBUILD table row describing a loopback test
- [x] `recovery/backup/`, `recovery/db/` still gitignored and contain no key patterns
- [x] Two device screenshots of this session committed; the 401 screen was not retained and TEST_REPORT says so
- [x] **`gradle.properties` hard-coded `org.gradle.java.home` to an absolute path on this machine, pointing at a git-ignored JDK.** A non-existent value is a HARD build failure, not a fallback — so a fresh clone on any other machine could not build. Commented out; **JDK 17 via `JAVA_HOME` is now the requirement** (AGP 8.5.2 will not build on 11)
- [ ] **NEW MACHINE: export `JAVA_HOME` to a JDK 17 before the first `./gradlew`** (Android Studio's bundled JBR 17 works)
- [ ] **Test device disconnected mid-sweep** — on-device re-verification must be redone on the new machine

## PHASE 1 — Deep Audit (2026-10-07)

Instruction list committed BEFORE execution begins (AGENTS.md: the repo is the
memory; chat is not). Workflow position per `docs/AI_HANDOFF.md` §18: Phase 0
Baseline is closed at `29e8bac` (`docs/00-baseline/`); the next phase is
**PHASE 1 Deep Audit**.

### Settled owner decisions (2026-10-07)

- **V4.5 perf gate → option (a): ACCEPT the hardware floor.** Measured
  93–116 ms average for 10k cards through the production `queueFor`; the
  per-step breakdown shows six sequential Room round-trips of 2–13 ms with no
  hotspot left. Budget is raised to **150 ms asserted average** (headroom over
  the measured worst 136 ms plus the documented ±25 ms run-to-run noise) and
  the gate is no longer claimed to be 50 ms. Options (b) UNION ALL + covering
  index and (c) queue cache were declined: (b) forces a Room schema change
  (index migration) against the stay-at-v6 rule, (c) trades freshness for
  latency.
- **Gold-backup restore → CANCELLED; a fresh export becomes the new gold.**
  `STATUS_FOR_REVIEW.md` §4 justified the restore with "the device currently
  holds an empty database" — that premise is **false**: `docs/00-baseline/
  DATA_BASELINE.md` §5 measured the pulled device at 7 courses / 15 sessions /
  3 tasks / 6 plan_chunks / 1 study_log / 1 deck / 5 cards on 2026-10-06,
  strictly richer than the 2026-09-25 gold (2/4/1/0 cards). Restoring it would
  have destroyed newer data. The 09-25 file stays as a historical archive; a
  fresh in-device export taken this session is the new gold.
- **Phase 1 is AUDIT-ONLY with exactly one fix exception: BUG-001.** The weekly
  planner destroys the owner's day plan on one deterministic tap
  (`OBSERVED_BUGS.md`, reproduced 2026-10-06), so it is fixed in this phase as
  a safety exception. BUG-002/003/018 and all other fixes wait for Phase 6.
- **AI key cleanup authorized** (needs one device unlock): complete the reboot
  round-trip, delete throwaway `test-key-123`, reset consent, disable remote
  mode — closes the open sub-item at line ~126 above.
- **Gateway 401 authorized**: owner replaces the rejected key in «کلید API»;
  then one real «آزمون اتصال» success + one real chat reply closes the
  second-pass open items above.

### Acceptance criteria — Phase 1 is done when ALL hold

1. `docs/01-audit/AUDIT.md` exists; all **12 Phase-0 unknowns** marked
   resolved / quantified / blocked-with-reason.
2. `docs/01-audit/BUG_TRIAGE.md` covers all **21 bugs**: root cause to a code
   line, repro status, evidence class, fix plan.
3. All **15 instrumented tests** run once in a secured backup window, results
   recorded in TEST_REPORT.
4. **BUG-001** fixed + regression test + on-device verification with the
   15-table digest restored afterwards.
5. V4.5 gate **green at the new budget**.
6. New gold export designated; `STATUS_FOR_REVIEW.md` §4 premise corrected.
7. AI-key cleanup and the gateway round trip executed (owner-present moments).
8. Gates green: unit + `audit_strings` + both builds + install + 0 FATAL +
   AppClock grep; STATUS regenerated with `git diff` inspected; pushed.

### Work items, in commit order

- [ ] **1.0** Commit this instruction list. — DONE as this commit.
- [x] **1.1** Data safety: fresh JSON export → new gold in `recovery/backup/`
      + `pretest_backup.sh backup` snapshot; correct the §4 premise.
      — DONE 2026-10-07 (device clock 10-08): snapshot
      `/tmp/hamdars-pretest/20261008-124410` (digest), in-app export pulled to
      `recovery/backup/hamdars-backup-2026-10-08.json` (v6, 24.7 KB) = **new
      gold**; counts match the snapshot modulo the documented `chellehs`
      evaluateAll growth (6→8). STATUS §4 premise corrected.
- [x] **1.2** V4.5 budget raise (`VocabQueuePerf10kTest` 50 → 150 ms asserted
      average) + wording in TEST_REPORT / this file / REBUILD where it says
      "NOT MET". — DONE 2026-10-07: test renamed `seededQueueBuild_10k_withinBudget`,
      TEST_REPORT Item 2 has a DECIDED section, this file's V4.5 entry resolved.
      (REBUILD.md never claimed 50 ms — no edit needed.)
- [x] **1.3** **BUG-001 fix** (safety exception): clip the weekly window start
      to today in `PlanService.generateWeekly()` so past days are neither
      planned nor deleted; generalise `AutoPlanner`'s `todayIso`-only past
      guard to every past date; regression tests (multi-day window containing
      past days; Wednesday tap preserves/replaces only today-and-later);
      device repro under snapshot → verify fix → restore digest.
      — DONE 2026-10-08: both fixes + `PlanServiceWeeklyTest` (3 tests,
      fake DAOs pinning the delete range) + 2 `AutoPlannerNowBoundTest`
      past-date tests; 634/634 unit green, audit 0, 0 FATAL. Device proof
      (Thursday 2026-10-08 tap): pre 8 plan_chunks → post 12 — the 4 new
      rows all dated 10-08/10-09, yesterday's AUTO rows (24–26) survived
      (old code would have deleted them from Sat 10-03), zero past-dated
      inserts, at-risk flag correct («۱ بلاک در خطر»). Exact revert to the
      fresh pre-pull verified over all 15 digest tables + plan_chunks;
      evidence `test-evidence/bug001_weekly_regeneration_fixed_20261008.png`.
- [x] **1.4** Instrumented window: `pretest_backup.sh backup` → all 15
      androidTest (incl. the updated perf gate) → `restore-if-wiped` →
      15-table digest + `STUDYLOG_COUNT` baseline/after.
      — DONE 2026-10-13: 14/15 green in run 1 (perf gate
      `seededQueueBuild_10k_withinBudget` passed on device); `ModelBenchTest`
      failed on the default `/data/local/tmp` scan (listFiles null from the
      test UID on this API level) → rerun with `-e models
      /data/local/tmp/qwen15b.task` → BUILD SUCCESSFUL, 20/20 prompts
      (19 valid, avg ~34.4 s/prompt; evidence
      `test-evidence/bench_qwen15b_20261013.txt`). So **15/15 green** with
      the bench-arg recipe documented. Collateral (owner-approved window):
      connected runs uninstalled the app → gold re-imported via
      `BackupDebugReceiver` DEBUG_RESTORE (GOLD-EXACT except chellehs 8→10
      launch-growth) and the 1.6 GB model re-seeded (`AI_SEED_MODEL`,
      sha256-verified, READY). STUDYLOG `written=0`, 0 FATAL. Follow-ups
      filed in 1.5: pretest script covers databases/ only (filesDir model
      wiped twice), tmp-scan needs a filesDir fallback, `/tmp` backups die
      on reboot, `/sdcard/Download` raw read is EACCES (receiver doc
      overclaims).
- [x] **1.5** `docs/01-audit/BUG_TRIAGE.md` — BUG-001…021 triaged.
      — DONE 2026-10-13: 1 CLOSED (BUG-001) · 20 OPEN with next steps;
      5 new Phase-1 findings filed (BUG-024…028, incl. 1 HIGH); 4 owner
      calls + 2 incidents logged (see `docs/01-audit/BUG_TRIAGE.md`).
- [x] **1.6** Unknowns sweep — DONE 2026-10-13, all 12 closed out:
      Lint resolved online (1 intentional error + 28 warnings catalogued);
      BUG-003 reproduced on device + mechanism confirmed; growth-habit
      attribution answered in code (fail-at-evaluation; `firstMissedDate`
      dead); a11y static sweep done, TalkBack walk blocked (Samsung refuses
      adb enable — needs Settings-UI consent); perf baselined (cold start
      ~1 s, gfxinfo p50 24 ms, DB sub-ms, bench ~34 s/prompt);
      BUG_REPORT audited (B1–B16 holding, B17 deferred); @Preview count 0;
      ModelBench resolved via `-e models`; emulator stays blocked;
      Secure Folder resolved (no user 150). Detail: `docs/01-audit/AUDIT.md`.
- [x] **1.7** Risk-register validation (13 risks, 2 irreversible) +
      `docs/01-audit/AUDIT.md` — DONE 2026-10-13: all 13 validated
      (6 re-observed/extended, RISK-010 partly resolved, RISK-012 baselined);
      BUG_REPORT B1–B16 re-verified holding. (This entry written as part of
      the 1.7 close-out.)
- [x] **1.8** AI key cleanup on device + reboot round-trip — DONE 2026-10-13
      (unlocked): stored key deleted («کلید حذف شد»), consent reset via
      secured pull-edit-push (`LOCAL`, v0, NULL; digest intact), mode set
      LOCAL, then consent re-accepted through the real dialog (checkbox
      gate verified) → REMOTE; reboot round-trip verified (cold start
      943 ms, 0 FATAL, model file intact, REMOTE+consent intact, digest
      OK, key pipeline proven via `AI_SELF_TEST` → `AiError$Auth`).
- [x] **1.9** Gateway 401 — DONE to the funding boundary 2026-10-13: owner
      key entered by hand (51 chars, Keystore-saved), «آزمون اتصال» →
      «کلید نامعتبر است (۴۰۱/۴۰۳)». Root cause proven server-side, three
      ways (UI probe, `AI_SELF_TEST`, host curl): free-tier models 403
      `FreeTierError` (tier policy — same connection gets `/models` 200,
      so NOT IP-blocking; VPN will not help); paid `jev-1.13` reachable
      at 402 insufficient-funds. Owner decision: fund account for
      `jev-1.13` (48 models listed from the gateway); then set model name
      + re-test + chat reply. Key NEVER in repo (chat context only).
- [x] **1.10** Wrap: STATUS regen (inspect `git diff`), AI_HANDOFF §20 handoff
      note, TEST_REPORT rows, gates, push. — DONE 2026-10-13: STATUS
      regen inspected (634 tests, 222 PNGs, device ID); TEST_REPORT Phase 1
      section appended (key-free); `docs/AI_HANDOFF.md` §20 handoff note;
      `verify.sh` PASS (audit 0, 634 green); commits + push.

### Out of scope this phase (recorded, not forgotten)

B5 passphrase on-device / G3 alarm evidence / machine-switch re-verification
(device TODOs above) · C2 `ai_memory` · D3 9Router · BUG-002/003/018 fixes ·
the RTL-walk checkbox · owner's LAN-cleartext and latency items.

---

## Phase 5 — Technical Gate (2026-10-14)

Instruction list committed BEFORE execution begins (AGENTS.md: the repo is the
memory; chat is not). Workflow position per `docs/AI_HANDOFF.md` §18: Phase 4
Visual Gate complete at `dc7ea54`; the next phase is **PHASE 5 Technical
Architecture**.

### Entrance criteria
- All 5 Phase 4 deliverables exist and grounded in audited design package
- `verify.sh` PASS; gates green

### Acceptance criteria — Phase 5 done when ALL hold

1. `docs/05-tech/` exists with 5 deliverables:
   - **ARCHITECTURE.md** — package architecture, layer boundaries, service invariants, UI state contract, security & WebRemote
   - **DATA_MODEL.md** — unified task schema, work entities, private notes encryption, Room migration plan (v6→v7), eviction/cleanup
   - **DOMAIN_MODEL.md** — Kotlin data class contracts, enums (`TaskDomain`, `ProjectStatus`, `Priority`), repository interfaces, startup idempotency contract, model lifecycle
   - **TECH_DECISIONS.md** — binding technical decisions (TD-001..TD-XXX) covering DB migrations, repository architecture, encryption, test safety
   - **IMPLEMENTATION_PLAN.md** — 6 vertical slices for Phase 6, independently buildable/testable
2. Root `DECISIONS.md` synchronized with Phase 4 decisions (DECISIONS 14–18)
3. Root `FEEDBACK_LOG.md` updated with Phase 5 entry
4. `bash tooling/verify.sh` exits 0
5. Commit: `docs(tech): establish phase 5 technical architecture, data model, and implementation plan`

### Work items, in commit order

- [ ] **5.0** Append Phase 5 instruction list to `docs/TODO.md` + commit
  - Commit message: `docs(todo): append Phase 5 technical gate instruction list`

- [ ] **5.1** Author `docs/05-tech/ARCHITECTURE.md`
  **Contents:**
  1. **Package Architecture**
     - Domains: `study`, `work`, `personal` (feature packages under each)
     - Shared systems: `task`, `note`, `calendar`, `habit`, `focus`, `ai`
     - Cross-cutting: `core` (time, model, format, plan, pomodoro, srs, chelleh, report)
     - DI modules: `AppModule`, `AiModule`, plus per-domain modules
     - Reference: current structure in `app/src/main/java/com/hamdars/app/`
  2. **Layer Boundaries & Invariants**
     - **Repository Layer** (fulfills PD-006):
       - Specification: `TaskRepository`, `CourseRepository`, `HabitRepository`, `PlanRepository`, `ChellehRepository`, `VocabRepository`, `WorkRepository`, `NoteRepository`, `AiRepository`, `SettingsRepository`
       - Each repository wraps DAOs; no DAO exposed above this layer
       - Coroutine-safe, main-safety via IO dispatcher
     - **Service Invariant** (fulfills BUG-014 / PD-008):
       - All mutations route through Services / Repositories
       - Direct DAO access by WebRemote, AI agents, or any external caller is **forbidden**
       - Existing 9 WebRemote DAO call sites must be refactored to Service calls
     - **UI State Contract**:
       - MVI/MVVM ViewModels emit immutable `UiState` sealed classes
       - Single-time events via `SharedFlow` / `Channel` (no `LiveData` events)
       - Loading / Empty / Error / Success states explicit
     - **Security & WebRemote** (fulfills PD-005 / BUG-018):
       - Server socket bound to `127.0.0.1` only (never `0.0.0.0`)
       - All endpoints require `Authorization: Bearer <token>` header
       - Token stored in `EncryptedSharedPreferences` ("hamdars_webremote")
       - Unauthenticated LAN wildcard endpoints rejected at startup
  3. **Dependency Rules**
     - `ui` depends on `domain` + `data` (via Repository interfaces)
     - `domain` has **zero** dependencies on `data` or `ui`
     - `data` (Repository impls) depends on `domain` + Room
     - `core` is leaf (no deps on features)

- [ ] **5.2** Author `docs/05-tech/DATA_MODEL.md`
  **Contents:**
  1. **Unified Task Schema** (fulfills PD-001 / DECISION-004)
     - Exact SQL DDL for `tasks` table with:
       - `domain` enum column (`STUDY` | `WORK` | `PERSONAL`) NOT NULL DEFAULT 'PERSONAL'
       - Nullable typed FKs: `courseId` (study), `projectId` (work), `milestoneId` (work) with `ON DELETE SET NULL`
       - Indexes: `(domain, status)`, `(domain, dueAt)`, `(courseId)`, `(projectId)`, `(milestoneId)`
     - Room entity changes: add `domain`, `projectId`, `milestoneId` fields to `Task` entity
  2. **New Work Entities**
     - `work_projects`: id, name, description, status (ACTIVE/ARCHIVED/COMPLETED), color, startDate, endDate, createdAt
     - `milestones`: id, projectId (FK CASCADE), name, targetDate, status, createdAt
     - `meeting_notes`: id, projectId (FK SET NULL), title, content, createdAt, actionItemsJson (encrypted)
  3. **Private Notes Schema** (fulfills PD-010)
     - `notes`: id, domain, ownerEntity (task/project/milestone/null), title, payloadEncrypted (BLOB), nonce (BLOB), createdAt, updatedAt, isPrivate BOOL
     - AES-256-GCM spec: key derived from EncryptedSharedPreferences master key, per-note random nonce
  4. **Room Migration Plan** (v6 → v7)
     - **Target schema version: 7** (exportSchema = true)
     - Migration steps (non-destructive, zero data loss across all 15 existing baseline tables):
       - ALTER `tasks` ADD COLUMN `domain` TEXT NOT NULL DEFAULT 'PERSONAL'
       - ALTER `tasks` ADD COLUMN `projectId` INTEGER
       - ALTER `tasks` ADD COLUMN `milestoneId` INTEGER
       - CREATE INDEX `index_tasks_domain_status` ON `tasks` (`domain`, `status`)
       - CREATE INDEX `index_tasks_domain_dueAt` ON `tasks` (`domain`, `dueAt`)
       - CREATE INDEX `index_tasks_projectId` ON `tasks` (`projectId`)
       - CREATE INDEX `index_tasks_milestoneId` ON `tasks` (`milestoneId`)
       - CREATE TABLE `work_projects` (...)
       - CREATE TABLE `milestones` (... FK projectId CASCADE ...)
       - CREATE TABLE `meeting_notes` (... FK projectId SET NULL ...)
       - CREATE TABLE `notes` (...)
       - ALTER TABLE `ai_local_model` ADD COLUMN `fileExists` INTEGER NOT NULL DEFAULT 1 (for BUG-015/025)
       - ALTER TABLE `settings` ADD COLUMN `webremoteTokenHash` TEXT (for BUG-018)
  5. **Eviction & Cleanup** (fulfills BUG-016)
     - `ai_suggestions` capped at 100 rows
     - FIFO eviction in `AiRepository.insertSuggestion()` via `DELETE FROM ai_suggestions WHERE id IN (SELECT id FROM ai_suggestions ORDER BY createdAt ASC LIMIT ?)` with bound parameter
     - Mirror `ai_history` retention pattern (HISTORY_KEEP=100)

- [ ] **5.3** Author `docs/05-tech/DOMAIN_MODEL.md`
  **Contents:**
  1. **Kotlin Domain Contracts**
     - Enums: `TaskDomain { STUDY, WORK, PERSONAL }`, `ProjectStatus { ACTIVE, ARCHIVED, COMPLETED }`, `NoteVisibility { PRIVATE, SHARED }`, reuse existing `TaskType`, `TaskPriority`, `TaskStatus`, `PlanSource`, `StudySource`, `ChellehMetric`, `BiteKind`, `ChellehStatus`, `GrowthStatus`
     - Data classes: `Task` (extended), `WorkProject`, `Milestone`, `MeetingNote`, `Note` (with `isPrivate`, `encryptedPayload`), `AiSuggestion` (cap 100), `AiLocalModel` (add `fileExists`)
     - Repository interfaces (suspend fns): `TaskRepository`, `WorkRepository`, `NoteRepository`, `AiRepository`, etc.
  2. **Startup Idempotency Contract** (fixes BUG-005 / PD-007)
     - Architectural rule: **App launch must be strictly read-only** — no DB writes during startup
     - Chelleh/habit evaluation on launch:
       - Compute missed days / failures **lazily in memory** for UI projection only
       - Persist evaluations **only** on explicit user interaction (check-in, refresh tap, manual trigger)
       - No `ChellehEngine.evaluateAll()` or similar in `Application.onCreate()`, `Hilt` module init, or `MainActivity` startup path
  3. **Model Lifecycle: AI Local Model** (fixes BUG-015 / 025)
     - At startup, `AiRepository.verifyLocalModel()`:
       - Check `files/models/<fileName>` exists on disk
       - Verify non-empty SHA-256 matches `expectedSha256`
       - If absent/mismatch: transition `AiLocalModel.status` to `MISSING`
       - Prompt re-seeding via `AI_SEED_MODEL` broadcast
     - Prevents bogus `READY` states after file deletion / process death

- [ ] **5.4** Author `docs/05-tech/TECH_DECISIONS.md`
  **Contents:** Binding technical decisions (format per `docs/design/DECISIONS.md`)
  - **TD-001** Database migration strategy: v6→v7 non-destructive, zero data loss, exportSchema=true
  - **TD-002** Repository architecture: all DAOs wrapped, no DAO exposed above Repository layer (PD-006)
  - **TD-003** Service mutation invariant: all writes through Services/Repositories (BUG-014 / PD-008)
  - **TD-004** Encryption primitives: AES-256-GCM for Private Notes payloads, keys from EncryptedSharedPreferences master key
  - **TD-005** WebRemote binding: localhost-only, Bearer token auth (BUG-018 / PD-005)
  - **TD-006** Startup idempotency: read-only launch, lazy eval projection (BUG-005 / PD-007)
  - **TD-007** AI model lifecycle: file integrity check at startup, MISSING transition (BUG-015 / 025)
  - **TD-008** ai_suggestions retention: FIFO cap 100 rows (BUG-016)
  - **TD-009** Test safety tooling (BUG-024 / BUG-027): `pretest_backup.sh` snapshots `databases/` **and** `files/models/`; persistent snapshots in gitignored `recovery/backup/`; `/tmp` prohibited for durable backups
  - **TD-010** Domain task routing: `domain` column routes to typed FKs (`courseId`/`projectId`/`milestoneId`)

- [ ] **5.5** Author `docs/05-tech/IMPLEMENTATION_PLAN.md`
  **Contents:** 6 Vertical Slices for Phase 6 (from AI_HANDOFF.md §8)

  | Slice | Scope | Buildable Artifact | Testable |
  |-------|-------|-------------------|----------|
  | **1. Foundation & Design System** | Tokens, `HamTheme`, `HamSheet`, `HamSkeleton`, `HamButton`, `HamCard`, `HamMarginRule`, `HamProgressRing`, `HamChip` | Debug APK + unit tests | Unit: token mapping, component render |
  | **2. Navigation Shell & Hub** | 4-tab bottom nav, backstack popping contract, Today Hub UI with margin rule + hero + rings | Debug APK + UI tests | UI: nav, backstack, RTL, fontScale 130% |
  | **3. Unified Data Layer & Tasks** | Room migration v6→v7, unified `TaskRepository`, Task UI with domain filtering (Study/Work/Personal chips) | Debug APK + unit + integration | Unit: repo, migration; UI: filter, create |
  | **4. Work Domain** | `WorkProject`, `Milestone`, `MeetingNote` entities + Repos + UI (list, detail, action items) | Debug APK | Unit: work repos; UI: project CRUD |
  | **5. Study & Personal Verticals** | Course/Exam preservation, Chelleh idempotency fix (BUG-005), Private Notes encryption (AES-256-GCM) | Debug APK | Unit: chelleh lazy eval, note encryption |
  | **6. AI Integration & Polish** | Local NL parsing modal, daily briefing, WebRemote security lock (BUG-018), AI model lifecycle (BUG-015/025) | Release APK | Unit: NL parser, briefing; UI: modal, WebRemote auth |

  - Each slice: independent `:app:assembleDebug`, `:app:testDebugUnitTest`, device verification
  - Dependencies: Slice N builds on Slice N-1
  - Backstack contract: pop to root on tab reselection, preserve scroll state

- [ ] **5.6** Synchronize root governance files
  - **`DECISIONS.md`**: Add Phase 4 decisions 14–18 (domain accents additive, RTL walk precedent, 130% font scale, modal confirmation inheritance, zero new deps)
  - **`FEEDBACK_LOG.md`**: Add Phase 5 entry (see template below)
  - Remove any duplicate/stray logs in subdirectories (e.g., `docs/design/FEEDBACK_LOG.md` if exists)

- [ ] **5.7** Run `bash tooling/verify.sh`; confirm PASS

- [ ] **5.8** Commit + push
  - Commit message: `docs(tech): establish phase 5 technical architecture, data model, and implementation plan`

### Template — FEEDBACK_LOG.md Phase 5 Entry

```
## Phase 5 — Technical Gate Exit Review (2026-10-14)

**Acceptance:** all 5 deliverables green, verify.sh exit 0, gates PASS.

**Deliverables created:**
- docs/05-tech/ARCHITECTURE.md — package arch, layer boundaries, security
- docs/05-tech/DATA_MODEL.md — unified task schema, work entities, migration v6→v7
- docs/05-tech/DOMAIN_MODEL.md — domain contracts, startup idempotency, model lifecycle
- docs/05-tech/TECH_DECISIONS.md — TD-001..TD-010
- docs/05-tech/IMPLEMENTATION_PLAN.md — 6 vertical slices for Phase 6

**Key architectural decisions:**
- Unified tasks with domain enum + typed FKs (PD-001/DECISION-004)
- Read-only startup with lazy Chelleh eval (BUG-005/PD-007)
- Service mutation invariant enforced (BUG-014/PD-008)
- Private Notes AES-256-GCM (PD-010)
- WebRemote localhost + Bearer token (BUG-018/PD-005)
- ai_suggestions FIFO cap 100 (BUG-016)
- pretest_backup.sh covers files/models + recovery/backup (BUG-024/027)

**Migration:** v6→v7 non-destructive, zero data loss across 15 baseline tables.

**Next Phase gate:** Phase 6 — Slice 1 Foundation & Design System
```

### Risks & Mitigations

| Risk | Mitigation |
|------|------------|
| Migration v6→v7 breaks on-device data | Room `validateMigration()` in unit tests; pretest_backup.sh before any connected test |
| WebRemote localhost binding breaks LAN dev | Document `adb reverse` tunnel workflow; no fallback to 0.0.0.0 |
| Private Notes encryption key loss | Key never in backup; derive from Keystore-backed master key; re-seed on reinstall |
| ai_suggestions cap loses recent suggestions | FIFO eviction = oldest first; 100-row cap preserves recency; configurable if needed |
| Startup idempotency breaks existing habit streaks | Lazy projection shows correct UI; explicit check-in persists; test with ChellehServiceTest |

### Dependencies Already Satisfied (from Phase 4)

- Design package audited at `docs/design/DESIGN_PACKAGE_AUDIT.md`
- 19 mockup reference PNGs at `docs/design/reference/`
- Phase 4 deliverables complete: `docs/04-visual/` (5 files)
- `DECISIONS.md` has 13 documented decisions + Phase 4 decisions 14–18 to add
- `FEEDBACK_LOG.md` exists with Phase 0–4 entries
- `audit_strings.py` discipline verified: 0 violations
- AppClock is the only source of `now()` — confirmed via grep
- Services-only writes pattern observed (TaskService, PlanService, etc.)

### Success Path Summary

1. Append Phase 5 instruction list to TODO.md + commit
2. Create `docs/05-tech/` + 5 deliverable files
3. Update root `DECISIONS.md` with decisions 14–18
4. Update root `FEEDBACK_LOG.md` with Phase 5 exit review
5. Run `verify.sh` → exit 0
6. Commit + push all changes

---

## Phase 6 — Slice 3 correction (2026-10-14)

**Scope: P0 migration blocker + portability regression. Slice 3 acceptance is NOT
part of this work — review happens independently.**

- [x] **C1** Fix `MIGRATION_6_7` (`app/src/main/java/com/hamdars/app/data/db/Migrations.kt`):
      missing `,` between `` `createdAt` TEXT NOT NULL `` and `FOREIGN KEY(...)` in the
      `milestones` and `meeting_notes` CREATE TABLE statements. SQL must exactly match
      `createSql` in `app/schemas/com.hamdars.app.data.db.HamdarsDatabase/7.json`.
      (Confirmed: lines 263 and 281; a v6→v7 upgrade currently dies with a SQLite
      syntax error. Indices/FKs already match the schema — the comma is the only drift.)
- [x] **C2** Add `migrate6To7` test (`app/src/androidTest/.../data/db/MigrationTest.kt`),
      following the existing pattern: create v6, seed a task row, run `MIGRATION_6_7`,
      `runMigrationsAndValidate(TEST_DB, 7, true, ...)`, assert the seeded row is
      preserved and the three new tables are usable.
      *(Checkbox ticked 2026-10-31 with evidence: the test exists at
      `MigrationTest.kt:145` (`migrate6To7_addsWorkDomainTables`, `validateDroppedTables`
      via `runMigrationsAndValidate(TEST_DB, 7, true, MIGRATION_6_7)`) and ran green
      on device 2026-10-29, 6/6 — see the C1–C4 close-out note below. The box was
      simply never ticked; this is a doc fix, not new work.)*
- [x] **C3** Revert the portability regression in `gradle.properties`: remove the
      machine-specific `org.gradle.java.home=/home/mohammad/...` line (re-added by
      49b67b9; removed once by ae3c499 with the documented rationale), restore that
      rationale comment. Keep `--add-opens` jvmargs only if empirically justified
      (no MockK/reflection found in either test source set — default is remove; keep
      only with a cited failing test).
- [x] **C4** Verify: unit suite green, `audit_strings.py` exit 0, R8
      `assembleRelease` green, instrumented `MigrationTest` on device
      (`RZCW405PT1B`) with the mandatory device-safety order —
      `tooling/pretest_backup.sh backup` BEFORE, `restore-if-wiped` AFTER — and
      `tooling/verify.sh` PASS. Report states whether the instrumented test actually
      ran on device or only compiled.

**Acceptance:** both CREATE TABLE statements byte-match 7.json's shape;
`migrate6To7` locks the whole migration (entities + FKs + indices) via
`validateEntities=true`; fresh-clone build has no machine-specific path; all
gates green; commits pushed. Do NOT tick any Slice 3 acceptance box.

**C1–C4 done 2026-10-29.** `milestones`/`meeting_notes` CREATE TABLE now
semantic-identical to `7.json` (verified programmatically); `migrate6To7` green
**on device** (SM-A546E, 6/6 MigrationTest, `validateEntities=true`); R8 release
green; unit suite 637/0; `audit_strings` 0; `verify.sh` PASS with `JAVA_HOME`
exported — note the reverted `org.gradle.java.home` means gradle now *requires*
the documented `export JAVA_HOME=...` (system default is Java 11), which is the
portability contract ae3c499 documented. Slice 3 remains **not accepted** —
review is independent. Deviations: (a) two test-run iterations needed — first
for a wrong SET NULL expectation, second because the harness doesn't enable FK
enforcement (assertion now reads `PRAGMA foreign_key_list` schema metadata);
(b) connected test DID wipe app data (`after: missing`) → `restore-if-wiped`
recovered it, row-count digest verified.

---

## Phase 6 — Slices 4–6 (2026-10-31)

Instruction list committed BEFORE execution begins (AGENTS.md: the repo is the
memory; chat is not). Completes the Phase 6 implementation plan
(`docs/05-tech/IMPLEMENTATION_PLAN.md`) after Slices 1–3.

**Session environment:** fresh clone, `JAVA_HOME` → JDK 17, Android SDK 34
bootstrapped locally. Baseline verified on entry: **637/637 unit green,
`audit_strings` 0, AppClock grep clean, `master == origin/master`.**
**No test device is attached to this session** — every on-device gate (install,
0-FATAL logcat, RTL walk via accessibility tree, fontScale sweep, connected
tests with `pretest_backup.sh` before / `restore-if-wiped` after) is written
down per slice as an owner checklist and is NOT claimed as done. JVM gates
(unit suite, audit, both builds, AppClock grep) run before every commit.

**Deviations found on entry (reported per AGENTS.md, not silently decided):**

1. Slice 3's shipped schema is leaner than `DATA_MODEL.md` planned for v7:
   `work_projects` has no `status`/`description`/`startDate`/`endDate`;
   `meeting_notes` has no `actionItemsJson`; the `notes` table,
   `ai_local_model.fileExists` and `settings.webremoteTokenHash` were never
   created. Resolution: one **MIGRATION_7_8** lands all of them (4.1), because
   they were all in the original v7 plan and splitting them across three schema
   versions would churn the exported schemas for no benefit.
2. Slice 3 shipped **no JVM unit tests** for `TaskRepository` (only the
   androidTest migration test). Slice 4's test item covers the whole work CRUD
   surface, including the pre-existing Slice 3 paths.
3. `BACKUP_VERSION` is still 6 and the backup does not cover the work tables
   even though the DB is at v7 — extended in 4.6.

### Slice 4 — Work Domain

- [x] **4.1** Schema v7→v8: `MIGRATION_7_8` + entity updates
      (`work_projects` + `status`/`description`/`startDate`/`endDate`;
      `meeting_notes` + `actionItemsJson`; new `notes` table;
      `ai_local_model` + `fileExists`; `settings` + `webremoteTokenHash`);
      bump `HamdarsDatabase` to 8; export `8.json`; add `migrate7To8`
      androidTest following the C2 pattern (owner runs it on device).
      — DONE 2026-10-31: `MIGRATION_7_8` in `Migrations.kt`, registered in
      `AppModule`; entities extended; `Note` + `NoteDao` added; `8.json`
      exported and programmatically byte-matched against the migration SQL
      (columns, affinities, NOT NULL, indices); `migrate7To8` androidTest
      written (compiles; device run is on the owner checklist). 637/637 unit
      green, audit 0. NOT NULL ALTERs carry SQLite DEFAULTs exactly like
      MIGRATION_5_6's `vocabReminderTime` — entities declare no Room
      defaultValue, so TableInfo validation ignores them.
- [x] **4.2** `WorkRepository` (+ impl) owns all Work-domain CRUD moved behind
      one door: project status transition rules (`ACTIVE → COMPLETED →
      ARCHIVED`, no skipping back from ARCHIVED), milestone/meeting-note
      validation, cascade-aware deletes. `TaskRepository` keeps task-only
      surface and delegates work FK lookups.
- [x] **4.3** Services: `WorkProjectService`, `MilestoneService`,
      `MeetingNoteService` — validation + orchestration live here, not in
      ViewModels (AGENTS.md invariant).
- [x] **4.4** Action items in `meeting_notes.actionItemsJson`: AES-256-GCM
      encrypted JSON list (`EncryptedSharedPreferences` key store
      `hamdars_notes_keys`, per-note 12-byte nonce — same primitive family as
      `ApiKeyStore`; spec §3 DATA_MODEL).
- [x] **4.5** UI: «پروژه‌ها» entry + `work` / `work/{id}` routes; project list
      with status filter chips (فعال / تکمیل‌شده / بایگانی) + empty state;
      project detail with tabs (نمای کلی / تسک‌ها / میلستون‌ها / یادداشت‌ها);
      milestone CRUD rows; meeting-note editor with action-item extraction.
      Built from the Ham kit (HamSheet, HamButton, HamCard, HamChip,
      HamEmptyState); RTL notes in the commit message; no `left`/`right`
      alignments.
- [x] **4.6** `BackupService`: export/import the work tables (+ `notes` when
      Slice 5 lands, same format), bump `BACKUP_VERSION` 6 → 7; old v1–v6
      backups still import (missing tables = empty).
- [x] **4.7** JVM unit tests: repo validation errors, status-transition rules,
      cascade delete via in-memory Room, action-item encrypt/decrypt
      round-trip + tamper failure, backup round-trip incl. new tables.
- [x] **4.8** Gates: `testDebugUnitTest` + `assembleDebug` + `audit_strings` +
      AppClock grep green; conventional commit; push at session end.

### Slice 5 — Study & Personal Verticals
      — DONE 2026-10-31: `data/repo/WorkRepository.kt`; work CRUD moved out of
      TaskRepository (its work methods had zero call sites). Concrete-class
      pattern follows the shipped TaskRepository style rather than the
      DOMAIN_MODEL interface style — same deviation class as Slice 3, recorded
      here rather than decided silently.
      — DONE 2026-10-31: `service/WorkServices.kt` + `ProjectStatus`/
      `MilestoneStatus` rules (forward-only lifecycle, ACTIVE>ARCHIVED abandon
      shortcut, frozen ARCHIVED, project-existence checks, Persian errors).
      — DONE 2026-10-31: `NoteCrypto` (AES-256-GCM, 12-byte SecureRandom
      nonce, `v1.` envelope) + `KeystoreNoteKeyProvider` (`hamdars_notes_keys`
      ESPrefs, same MasterKey family as ApiKeyStore) + `ActionItemCodec`.
      Fail-closed on tamper; blank items drop; empty = NULL column.
      — DONE 2026-10-31: `ui/screens/work/WorkProjectsScreen.kt` (status
      filter chips + HamSheet form) + `WorkProjectDetailScreen.kt` (4 tabs:
      نمای کلی/میلستون‌ها/یادداشت‌ها/تسک‌ها; milestone Jalali date picker;
      meeting-note editor with action items + «استخراج از متن»). More entry
      «پروژه‌ها», routes `work`/`work/{id}`. RTL: AutoMirrored back arrow,
      start-aligned margin rule, zero left/right literals. On-device RTL walk
      + fontScale sweep remain on the owner checklist.
      — DONE 2026-10-31: BACKUP_VERSION 7; work_projects/milestones/
      meeting_notes/notes exported + imported with FK sanity (Persian errors);
      parents inserted before tasks so runtime FK checks pass; v1–v6 backups
      still import (missing sections = empty). Parse+validate extracted to
      `BackupParser` (pure JVM) for unit testing.
      — DONE 2026-10-31: `WorkServicesTest` (19 tests: crypto round-trips,
      tamper/wrong-key/wrong-nonce fail-closed, lifecycle + abandon rules,
      milestone toggle/freeze, sealed action items never stored plaintext,
      note update keep-vs-reseal) + `BackupParserV7Test` (7 tests: v7 parse,
      v6-without-work imports empty, all four FK rejections, version gate
      1–7). DEVIATION from the original wording: cascade delete is NOT
      JVM-tested (no Robolectric in the project) — it is pinned by the
      androidTest FK assertions (`PRAGMA foreign_key_list`, validateEntities)
      and the owner runs the connected suite.
      — DONE 2026-10-31: 663/663 unit, audit 0, AppClock grep clean,
      assembleDebug + assembleRelease (R8) both green.

- [x] **5.1** **BUG-005 fix:** remove `chellehService.evaluateAll()` from the
      `HamdarsApp` startup path; add a read-only
      `ChellehService.computeEvaluation(habitId)` (pure projection, no writes);
      persist only on check-in / grace backfill / manual refresh / Chelleh
      detail open / midnight alarm (DOMAIN_MODEL §2). Unit test proving
      **zero DB writes on a cold-start projection** (in-memory Room row-count
      digest before/after).
- [x] **5.2** `NoteRepository` + AES-256-GCM payload encryption exactly per
      DATA_MODEL §3 (`hamdars_notes_keys` prefs, 12-byte `SecureRandom` nonce,
      `payloadEncrypted` BLOB + `nonce` column); tamper → fail closed with a
      Persian error, never a silent empty note.
- [x] **5.3** Notes UI: entry point, list (domain filter), create/edit sheet,
      private-lock toggle (`isPrivate`), delete. Course/Exam screens untouched
      (preservation rule).
- [x] **5.4** Unit tests: encryption round-trip, wrong-key/tamper failure,
      lazy evaluation no-write, note CRUD validation.
- [x] **5.5** Gates + commit per step.

### Slice 6 — AI Integration & Polish
      — DONE 2026-10-31: startup call removed from HamdarsApp; pure
      `computeEvaluation(habitId)` added; persistence now only on check-in /
      grace backfill / Chelleh detail open (`refresh()` evaluates first) /
      evening nudge alarm (`fireChelleh`). Today growth rows project the lazy
      truth («این چله طبق ارزیابی ناتمام مونه») without writes.
      `ChellehServiceLazyTest` (3 tests) pins zero-writes on projection with a
      write-counting DAO double.
      — DONE 2026-10-31: `data/repo/NoteRepository.kt` over the v8 `notes`
      table; seal-on-create, keep-when-unchanged (null payload), re-seal on
      edit; Persian validation errors; tampered rows fail closed via
      `decryptNote` («باز کردن این یادداشت ممکن نشد»).
      — DONE 2026-10-31: `ui/screens/notes/NotesScreen.kt` + route `notes` +
      More entry «یادداشت‌های خصوصی». Domain filter chips (همه/تحصیل/کار/شخصی),
      lock badge for private notes, HamSheet create/edit, delete. Course/Exam
      screens untouched. On-device RTL walk + fontScale sweep: owner checklist.
      — DONE 2026-10-31: crypto round-trip/tamper/wrong-key/wrong-nonce are
      pinned in WorkServicesTest (Slice 4); `NoteRepositoryTest` (6 tests)
      pins the repository contract: sealed-on-create, keep/re-seal on update,
      Persian validation, fail-closed tamper, missing-row error. Lazy
      evaluation no-write pinned in ChellehServiceLazyTest.
      — DONE 2026-10-31: 672/672 unit, audit 0, AppClock grep clean,
      assembleDebug green.

- [x] **6.1** **BUG-016:** `ai_suggestions` FIFO cap 100 rows after every
      insert (mirror the `ai_history` `HISTORY_KEEP` pattern, bound parameter)
      + retention unit test.
- [x] **6.2** **BUG-015/025:** `verifyLocalModel()` at startup — file exists +
      non-empty + SHA-256 vs `expectedSha256`; thread the expected hash through
      the seed/import paths (no more `""` callers); transition to `MISSING`
      with `fileExists=false`; re-seed via `AI_SEED_MODEL` reuses the verified
      path; Persian MISSING banner string.
- [x] **6.3** **BUG-018:** WebRemote hardening — server socket bound to
      `127.0.0.1` only; every `/api/*` route except `/api/login` requires
      `Authorization: Bearer <token>`; token in `EncryptedSharedPreferences`
      (`hamdars_webremote`), hash in `settings.webremoteTokenHash`; unreadable
      token → refuse start + 503 (fail closed, never open).
- [x] **6.4** **BUG-014:** the WebRemote direct-DAO call sites route through
      services (`CourseService`/`HabitService` with validation), per
      ARCHITECTURE §2.
- [x] **6.5** Local NL parsing modal: `EnhancedPersianParser` results rendered
      as stacked drafts (reuse the StackedDrafts pattern), works with AI mode
      `NONE`, creation still only via `TaskService.createTask`.
- [x] **6.6** Daily briefing: `BriefingService` composes today's schedule,
      deadline countdowns, habit status, Chelleh progress (local template,
      Persian digits); rendered as a Today card; no notification scheduling
      changes without a device test (deferred to owner).
- [x] **6.7** Release build green (`assembleRelease`, R8) + host-side 16 KB
      alignment check (`tooling/check_16kb_alignment.py`); device install
      deferred to owner.
- [x] **6.8** Gates + commit per step.

### Session close
      — DONE 2026-10-31: `AiDao.pruneSuggestions(keep)` (bound parameter,
      mirrors pruneHistory) + prune-after-insert in `addSuggestion`;
      AiSuggestionsRetentionTest (2 tests) pins cap/keep-newest/decisions.
      — DONE 2026-10-31: `AiSettingsRepository.verifyLocalModel()` — READY rows
      re-hash the file; missing/empty/corrupt → MISSING + fileExists=false;
      healthy rows are NOT rewritten (steady-state launch stays write-free —
      the one allowed startup write is the self-heal). expectedSha256 is now
      threaded through the SAF import (hashed BEFORE install, verified
      against at rename) and the debug AI_SEED_MODEL receiver. Persian
      MISSING banner in AiSettingsSections. VerifyLocalModelTest (6 tests).
      NOTE: `settings.webremoteTokenHash` stays a reserved NULL column — the
      shipped WebRemote passphrase hash already lives in the ESPrefs-backed
      `hamdars_webremote` store which never enters backups (SAFER than the
      exported settings table); same reserved-column pattern as
      `AiRemoteConfig.retryMax`.
      — DONE 2026-10-31: `WebServer` binds 127.0.0.1 only (never the
      wildcard); WebRemoteScreen rewritten for the localhost + `adb reverse`
      workflow (LAN address + LAN-sniffing warning removed, replaced by the
      loopback-only notice); Bearer gate + fail-closed passphrase store were
      already shipped (Part B/P0) and are unchanged. WebServerLoopbackTest:
      loopback connect succeeds, site-local connects are refused (skips the
      probe on hosts with no site-local address).
      — DONE 2026-10-31: `CourseService` (courses + sessions, day/time
      validation) + `HabitService` (habits + checks, 1..7 target, idempotent
      check) own the writes; WebApi no longer holds course/session/habit DAOs
      and maps service IllegalArgumentExceptions to HTTP 400 at its boundary.
      WebApiServicesTest (4 tests) pins the validation rules.
      — DONE 2026-10-31: the Today FAB («ثبت سریع») now opens a HamSheet
      hosting the existing QuickAddBar (sentence → rule-based parse → stacked
      drafts → transactional confirm via TaskService; works with AI = NONE)
      plus a «فرم دستی» path; single-draft confirm prefills the manual form
      exactly like the Tasks screen. No new parser code — the shipped one is
      the deliverable.
      — DONE 2026-10-31: `service/BriefingService.kt` — classes with start
      times, due-today + overdue counts, habits x/y, chelleh day-of-40 via the
      LAZY projection (read-only by construction); Persian digits throughout.
      Rendered as the «خلاصه امروز» card on Today (rebuilt when tasks/habits/
      checks change). No notification changes. BriefingServiceTest (3 tests,
      including zero-writes while building).
      — DONE 2026-10-31: assembleRelease green (R8; sandbox needed
      kotlin.compiler.execution.strategy=in-process for memory),
      check_16kb_alignment.py PASS (libllm_inference_engine_jni.so
      DATA offset % 16384 == 0). Device install remains on the owner list.
      — DONE 2026-10-31: 689/689 unit (+17 Slice 6 tests), audit 0,
      AppClock grep clean, both builds green.

- [x] **S.1** `TEST_REPORT.md` rows for everything above, explicitly marking
      which evidence is JVM/host-side and which awaits the owner's device.
- [x] **S.2** `DECISIONS.md` entries: schema v8 single-migration decision,
      backup v7, deviations 1–3 above, WebRemote token contract.
- [x] **S.3** `FEEDBACK_LOG.md` session entry.
- [x] **S.4** `bash tooling/verify.sh` PASS; `STATUS_FOR_REVIEW.md` regenerated
      (`gen_status.sh` without a device — device fields marked unavailable).
- [x] **S.5** Push; `master == origin/master`.

**Owner device checklist (cannot run in this session):** install debug+release
APKs, 0-FATAL logcat scan, `migrate7To8` connected test with
`pretest_backup.sh backup` BEFORE and `restore-if-wiped` AFTER, RTL walk +
fontScale 130% sweep on the new Work/Notes screens, real quick-add golden
paths, WebRemote token round-trip over `adb reverse`.
      — DONE 2026-10-31: full Phase 6 Slices 4–6 section with gate table,
      new-test inventory, the byte-match check, sandbox memory notes, and
      the owner device checklist.
      — DONE 2026-10-31: DECISION-024 (one migration for the deferred v7
      plan), DECISION-025 (concrete-class repository pattern), DECISION-026
      (read-only startup except the model self-heal), DECISION-027 (loopback
      WebRemote + reserved webremoteTokenHash).
      — DONE 2026-10-31: FEEDBACK-007 (per-slice highlights, totals,
      deviations 1–4, owner device checklist).
      — DONE 2026-10-31: verify.sh **PASS** (with JAVA_HOME exported per the
      portability contract; the sandbox lacks `bc`, so verify's own count
      printout shows `?` — the real count is 689/0, verified independently
      from the XML results). STATUS regenerated: schema 8, 689/0, device
      fields empty (no adb in this session — the owner's machine fills them).
      — DONE 2026-10-31: pushed; `git rev-list --left-right --count
      master...origin/master` = `0 0`.
      — DONE 2026-10-31 (delivery): both APKs rebuilt from `be18f00`
      (clean tree) and attached to GitHub Release **`v1.0-alpha.1`**
      (prerelease) so the owner checklist starts from a download, not a
      local build: `HamDars-v1.0-alpha.1-release.apk` (29,469,912 B, R8,
      16 KB check PASS, apksigner verified), `...-debug.apk` (47,386,757 B)
      and the fresh R8 `mapping.txt`; release notes carry the sha256 hashes
      and the backup-first install order (§12.1; §13.1a debug signing — not
      for distribution). Sandbox notes for re-running: the 4 GB cgroup +
      10-min command cap killed two daemon attempts at compileReleaseKotlin
      (OOM-killed at ~3.2 GB anon during R8/package on the third); the build
      that landed used `kotlin.compiler.execution.strategy=in-process` +
      `-Xmx2400m` for the R8 stage and a small-heap (`-Xmx1400m`) retry for
      `packageRelease` after R8 outputs survived; a detached double-forked
      client keeps the daemon alive across command timeouts.
      verify.sh **PASS** again post-rebuild (689/0 recounted from the XML
      results — sandbox still lacks `bc`).

---

## UI Redesign "Lazhvard" (branch `ui-redesign`, started 2026-11-09)
Owner instruction: delete the whole UI layer and redesign it from scratch,
all at once, on a new branch. `master` is untouched until the owner merges.

Constraints discovered before starting (recorded so the plan is honest):
- No Android SDK / Gradle mirrors reachable from the authoring sandbox, so NOTHING
  here has been compiled. Owner must run the Done-criteria below on their machine.
- 22 ViewModels + their state classes live INSIDE the screen files, and 15 unit
  tests import UI code. They are domain logic and are KEPT; only composables,
  theme and kit are replaced.

Instruction list (tick as done, one commit per item):
- [x] L0 Design plan: `DESIGN_V5.md` (palette, type, layout, principles) — reviewed against the brief
- [x] L1 New theme + tokens + motion in `ui/lazhvard/theme/` (AA contrast test kept/updated)
- [x] L2 New kit in `ui/lazhvard/kit/` (button, row, sheet, input, chip, progress, empty, skeleton)
- [x] L3 New shell: nav, tab bar, quick-add entry, gate/onboarding wiring
- [ ] L4 Screens: Today (done), Tasks (done: LzTasksScreen + LzTaskSheet + LzTaskDetailSheet), Calendar, Timetable, Courses(+detail), Pomodoro
- [ ] L5 Screens: Vocab(list/deck/review), Chelleh(wizard/detail), Habits, Notes, Work(+detail)
- [ ] L6 Screens: Chat, AI settings, More/Settings/Backup/WebRemote/Report/FixedBlocks/About/Guide
- [ ] L7 Swap: point `MainActivity` at the new shell, delete old `ui/theme`, `ui/kit`, old composables
      (strip only `@Composable` code from files that also hold ViewModels); fix tests
- [ ] L8 Owner verification: unit tests, `audit_strings.py`, assemble, install, 0 FATAL,
      RTL walk per screen (name the RTL-prone elements in each commit), 130% font
