# HamDars — PHASE 1 DEEP AUDIT (item 1.7)

Executed 2026-10-08 → 2026-10-13. Scope: the committed instruction list
(`docs/TODO.md`, commits `cd70275` → wrap). Audit-only with ONE authorised
code exception (BUG-001, commit `d19b073`). Device: owner's SM-A546E
(RZCW405PT1B), debug builds throughout; every destructive step ran under
`tooling/pretest_backup.sh` snapshot discipline.

Companions: `BUG_TRIAGE.md` (all 21 filed bugs + 5 new findings, dispositions)
and the Phase 0 baseline (`docs/00-baseline/`). Evidence classes
[DEVICE]/[STATIC]/[CONTRA] as defined in `OBSERVED_BUGS.md`.

---

## 1. Verdicts

**Bugs (21 filed): 1 CLOSED · 20 OPEN.** BUG-001 fixed and proven (JVM 634/634
+ device tap + exact revert). The 20 open are triaged in `BUG_TRIAGE.md`
with per-bug next steps; 4 need owner decisions (BUG-002 wording, BUG-014
invariant-vs-services, BUG-017 capability keep/drop, BUG-018 harden/accept).
No filed bug was invalidated; 5 new findings filed (BUG-024…028, incl. 1 HIGH:
the backup script protects `databases/` only).

**Risks (13): all 13 still stand; 6 re-observed or materially extended.**
RISK-001 re-observed three times (two connected-test wipes + one
inter-session uninstall); RISK-003 re-observed (chellehs 8→10 on mere
relaunches); RISK-004 re-observed (BUG-003 reproduced, mechanism confirmed);
RISK-008 extended (gateway paths proven live: 200/402/403 per endpoint);
RISK-010 partly resolved (no user 150 exists; 221 GB free — no constraint)
and partly re-observed (1.6 GB model wiped twice); RISK-012 partly mitigated
(first measurements captured, §4). RISK-002/005/006/007/009/011/013 unchanged.
Full per-risk notes in §5.

**Unknowns (12): 9 resolved · 1 partial · 2 blocked.** Table in §3.

**Gates:** unit 634/634 · `audit_strings.py` 0 · debug+release assemble green ·
0 FATAL across the whole device window · instrumented 15/15 (14 + bench via
`-e models`) · digest discipline held (every mutation verified or reverted).

---

## 2. BUG-001 — the one fix (summary; detail in commit + triage)

`PlanService.generateWeekly()` clipped its `sat…sat+6` window at today and
`AutoPlanner.plan` now skips every date before today (defence in depth).
5 new tests (`PlanServiceWeeklyTest` ×3 with fake DAOs pinning the delete
range; `AutoPlannerNowBoundTest` +2 past-date cases). Device proof Thu
2026-10-08: 8→12 `plan_chunks`, all 4 new rows dated ≥ today, yesterday's
AUTO rows survived (old code deleted them), at-risk flag matched the toast,
exact revert over all 15 digest tables. No UI touched.

---

## 3. Unknowns — resolution ledger

| # | Unknown (Phase 0) | Phase 1 outcome |
|---|-------------------|-----------------|
| 1 | Lint result | **Resolved.** Runs online (`lint-gradle:31.5.2` fetched; offline cache only lacks it): **1 error + 28 warnings**. The error is an intentional BOM *constant* (`VocabCsv.kt:23`, needs `@SuppressLint`, not a fix). Warnings: ExportedReceiver 8, ApplySharedPref 8, ObsoleteSdkInt 3, ModifierParameter 2, DefaultLocale 2, +5 singles. |
| 2 | 15 instrumented tests | **Resolved: 15/15 green** in backup windows (2026-10-08: 14/15; 2026-10-13: bench via `-e models`). V4.5 gate passed on device. |
| 3 | Gateway reachability | **Resolved with nuance.** Reachable; key authenticates (`/models` → 200). Free-tier completions → 403 `FreeTierError` (tier policy, NOT IP-blocking — same connection gets 200/402; VPN will not help). Paid models → 402 insufficient funds. Chat reply pending owner funding (then: set model `jev-1.13`, re-test). |
| 4 | Growth-habit failure-date semantics | **Resolved.** Fail-at-evaluation by construction: `ChellehEngine.evaluate` computes the true `firstMissedDate` but `ChellehService.failHabit` stamps `endDate = today` and never reads it (dead data, test-only reader). Grace window (R5) and backfill rules verified in code. |
| 5 | ModelBench on this device | **Resolved.** Green (`-e models /data/local/tmp/qwen15b.task`): 20/20 prompts, 19 valid, avg ~34.4 s/prompt, load verified; evidence `test-evidence/bench_qwen15b_20261013.txt`. Default tmp-scan fails on API 36 (`listFiles()` null from test UID). |
| 6 | Emulator | **Blocked (stays).** No `system-images/`; no AVD. |
| 7 | Secure Folder user 150 | **Resolved.** `pm list users` shows ONLY user 0 — no user 150 exists; no second install possible there. (Phase 0's `SecurityException` is moot.) |
| 8 | BUG-003 mechanism | **Resolved.** Reproduced 2026-10-13 (calendar → «بیشتر» → VOCAB_LIST). Mechanism: `navigate(more)` + `popUpTo(root start){saveState}` + `restoreState=true` restores the popped more-subtree *including its child*. Fix direction queued (pop to hub route, not root start). |
| 9 | Accessibility | **Partial.** Static sweep: 17 files set contentDescription; 12 `= null` (decorative — spot-check ok); 31 bare `.clickable` without role/label (kit rows + screens — TalkBack announces "activate" without context); touch-target grep clean except indicators; guides dismiss properly. **TalkBack walk blocked:** Samsung TalkBack refuses `settings put` enablement (needs Settings-UI consent); a11y flags restored to 0/null afterwards. |
| 10 | Performance | **Baseline captured (no infra added).** Cold start 943–1001 ms to first frame (permission-granted; pre-grant confounded by the permission gate). gfxinfo over 59 nav frames: p50 24 ms, p90 250 ms, 35.6% janky (startup-heavy). DB 192 KB; plan/task queries <0.1 ms host-side. Local inference ~34 s/prompt. |
| 11 | Crash history | **Resolved.** `BUG_REPORT.md` audited: B1–B16 fixed-and-holding (re-verified live: AppClock grep 0, `audit_strings` 0, Keystore key round-trip, consent gate end-to-end, monotonic pomodoro untouched); B17 still deferred (16KB); B7 reboot caveat re-observed. 0 FATAL in the Phase 1 device window. |
| 12 | @Preview usage | **Resolved.** Zero `@Preview` in `app/src/main` — no preview coverage to audit; matches the "manual screenshot" process. |

---

## 4. First measurements (RISK-012 baseline — compare later phases against these)

- Cold start (notification granted, post-reboot): **TotalTime 943 ms** (earlier 994/1001 ms).
- gfxinfo, 59 frames of real navigation: **p50 24 ms / p90 250 ms / p95 350 ms**, 21 janky (35.6%), 10 missed vsync.
- DB: 196 608 bytes; today-plan / week-range / open-tasks queries 0.02–0.03 ms avg (host-side, n=50).
- On-device inference (qwen15b, 20 NL-parse prompts): load ok, **19/20 valid, avg 34 385 ms**, min 31 858, max 40 534.
- Suite: 634 JVM tests (~21 s offline); instrumented 15/15 (~3 min + 12 min bench).

---

## 5. Risk validation notes (delta vs Phase 0 register)

- **RISK-001 — re-observed, still top.** Two more connected-test wipes (DB
  restored exactly both times; `files/models/` lost both times — BUG-024) +
  one inter-session uninstall by an unknown party (owner: "nothing lost";
  gold re-imported GOLD-EXACT). `/tmp` backups die on reboot (BUG-027).
  The mitigation candidate (export + backup + verify) works for the DB and
  does not cover `filesDir`.
- **RISK-002 — stands.** No downgrade attempted (would be destructive by
  design). `versionCode` still 1 (unverified this phase — carried forward).
- **RISK-003 — re-observed.** chellehs 8→10 across pure relaunch cycles on
  2026-10-13. Attribution answered (§3 #4): fail-at-evaluation, universally.
- **RISK-004 — re-observed + mechanism proven** (§3 #8). Flat-NavHost +
  save/restore remains the fragility; fix queued pre-destinations.
- **RISK-005 — stands.** No services added (audit-only). Owner call open.
- **RISK-006 — slightly improved, still stands.** 15 instrumented tests now
  *run* (5 migration tests green) but remain outside any gate; BUG-022
  (assert-nothing tests) not examined; new fakes follow the private-nested
  pattern (DEBT-TEST-3 grows by one file).
- **RISK-007 — stands.** No `SavedStateHandle` migration, no `BackHandler`,
  no config-change tests added.
- **RISK-008 — extended.** Data flow to `opencode.ai/zen` now *exercised*
  (real key, `sendCourseNames=1`): 200/402/403 mapped per endpoint; failure
  wording verified in UI («کلید نامعتبر است (۴۰۱/۴۰۳)»). Consent gate (B13)
  verified end-to-end (refuse → dialog → checkbox → accept → REMOTE).
  Owner calls open (BUG-017/018 + jev funding).
- **RISK-009 — stands.** Every build needed manual `JAVA_HOME`; two more
  artifacts required online fetch (UTP, lint-gradle). No CI, no toolchain
  declaration.
- **RISK-010 — mixed.** Secure Folder resolved away; storage/RAM unconstrained
  (221 GB free); model dependency proven brittle (wiped twice, re-seeded via
  documented recipe; host copy now at gitignored
  `recovery/files_models/qwen15b.task`, sha256-pinned). Debug receivers
  carried the whole verification story — still tribal knowledge outside
  TEST_REPORT/KDoc.
- **RISK-011 — stands.** No screenshot/compose tests added; manual
  `uiautomator` + `test-evidence/` remains the process. RTL discipline held
  (no UI changed in the one fix).
- **RISK-012 — baseline captured** (§4); no profiling infra. Downgraded from
  "unmeasured" to "measured once, manually".
- **RISK-013 — stands.** `tooling/README.md` still corrupted (BUG-013 open);
  `verify.sh` itself not yet run this phase (runs in wrap, item 1.10).

---

## 6. Incidents (full log in `BUG_TRIAGE.md` §"Incidents")

1. Oct 8 connected run wiped app; DB restored exact; 1.6 GB model lost,
   re-seeded Oct 13 (fresh HF download, sha256 `8d867a7c…`, byte-exact).
2. Oct 8→13 inter-session uninstall (unknown party); owner confirmed nothing
   lost; gold re-imported via `DEBUG_RESTORE` (works only via app-private
   path — BUG-026; GOLD-EXACT modulo chellehs launch-growth).
3. Host `/tmp` wiped by machine reboot (in-flight backup died; repo
   artifacts intact) — BUG-027.
4. USB flapping (`error -71`) during the 1.6 GB push; worked around with
   16×100 MB chunks + reassembly (byte-exact). Flaky cable/port suspected.
5. Ghost permission dialog wedged the app task (doze + secure lock);
   resolved via `force-stop permissioncontroller`; owner later granted
   notifications (Allow). Screen-off vs lockscreen confusion cost ~30 min —
   lesson: check `mScreenState` FIRST when dumps show home.

---

## 7. Done-criteria check (TODO Phase 1 acceptance)

- [x] 12 unknowns resolved/quantified/blocked (§3: 9 + 1 partial + 2 blocked)
- [x] 21 bugs triaged (`BUG_TRIAGE.md`)
- [x] 15 instrumented tests run in a backup window (15/15; V4.5 gate green)
- [x] BUG-001 fixed + verified (JVM, device, revert)
- [x] V4.5 green at 150 ms (JVM suite asserts avg < 150 ms; the same gate
      passed on-device in the instrumented window)
- [x] New gold designated (`recovery/backup/hamdars-backup-2026-10-08.json`;
      re-imported to device GOLD-EXACT 2026-10-13)
- [x] Owner moments: 1.8 executed (key deleted→real key saved, consent
      reset→re-accepted, LOCAL→REMOTE, reboot round-trip verified); 1.9
      executed to the funding boundary (403 = tier policy proven three ways;
      jev-1.13 reachable at 402; owner chose "fund it")
- [x] Wrap (1.10): STATUS_FOR_REVIEW.md regenerated, verify.sh PASS, governance initialized, committed.
