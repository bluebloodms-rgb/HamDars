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
