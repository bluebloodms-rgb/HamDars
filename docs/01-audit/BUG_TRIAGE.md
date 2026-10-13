# HamDars — BUG TRIAGE (Phase 1, item 1.5)

Date: 2026-10-13. Triager: opencode session (Phase 1 Deep Audit).
Source of evidence: `docs/00-baseline/OBSERVED_BUGS.md` (Phase 0, 21 findings —
0 CRITICAL, 3 HIGH, 12 MEDIUM, 6 LOW) + Phase 1 verification runs on
2026-10-08 (BUG-001) and 2026-10-13 (instrumented window, gold restore, model
re-seed). Full per-bug evidence stays in `OBSERVED_BUGS.md` and is NOT
duplicated here; this file records **disposition**: what Phase 1 proved,
closed, left open, or newly found — and what each needs next.

**Phase 1 verdict counts (21 filed): 1 CLOSED · 20 OPEN · 0 invalidated.**
Of the open: 2 HIGH, 11 MEDIUM, 7 LOW (BUG-001 was the third HIGH).
Plus **5 new Phase-1 findings** below (BUG-024…028): 1 HIGH, 2 MEDIUM, 2 LOW.

Phase 1 is audit-only with one authorised exception (BUG-001). Nothing else
below was changed in code; "Queued" means: accepted as real, fix belongs to a
later phase. "Owner call" means: needs the owner's decision before anyone
designs a fix.

---

## Disposition table

| ID | Severity | Status after Phase 1 | Needs next |
|----|----------|----------------------|------------|
| BUG-001 weekly planner writes into the past + destroys today | HIGH | **CLOSED** — fixed by `d19b073`, proven JVM (5 new tests, 634/634) + device (Thu 2026-10-08 tap: 8→12 chunks, all dated ≥ today, yesterday's AUTO rows survived, exact revert) | nothing; regression tests guard it |
| BUG-002 «برنامه هفتگی» labels a write-button and a read-tab identically | MEDIUM | OPEN, confirmed still present in 1.4 dumps | Owner call: Persian wording for the planner button (proposal: «چیدن برنامه هفته»), then rename |
| BUG-003 «بیشتر» tab strands on the last child route | HIGH | OPEN, symptom re-confirmed in scope of 1.6 (repro pending below) | 1.6 instrumented repro (navigation-only, non-destructive) |
| BUG-004 no tab renders selected on secondary routes | MEDIUM | OPEN, static evidence stands | Queued: tab-family matcher (`HamdarsNavApp.kt:187`) |
| BUG-005 cold start mutates growth-habit data silently | MEDIUM | OPEN, **re-observed in Phase 1**: chellehs 8→10 across the 2026-10-13 relaunches with zero user action | 1.6: failure-date attribution semantics; fix queued |
| BUG-006 dead `ui/screens/TimetableScreen.kt` stub | LOW | OPEN, still unreferenced | Queued: delete file |
| BUG-007 nine design-system components with zero call sites | LOW | OPEN | Queued: delete or wire (design decision) |
| BUG-008 vocab deck loading flag never read | MEDIUM | OPEN | Queued: one-line read + `HamSkeleton` |
| BUG-009 chat «ویرایش» navigation effect is a no-op | MEDIUM | OPEN | Queued: pass `onNavigate` in nav graph (`HamdarsNavApp.kt:335-340`) |
| BUG-010 two motion token systems + 35 raw literals | MEDIUM | OPEN | Queued: canonicalise (design decision) |
| BUG-011 four sheet/dialog mechanisms, migration incomplete | MEDIUM | OPEN, KDoc acknowledges | Queued: finish D4 migration screen by screen |
| BUG-012 duplicated helpers with divergent fallbacks | MEDIUM | OPEN | Queued: canonicalise; `audit_strings.py` cannot catch these |
| BUG-013 `tooling/README.md` corrupted by pasted output | LOW | OPEN | Queued: regenerate doc section |
| BUG-014 AGENTS.md DAO invariant false for WebRemote (9 sites) | MEDIUM | OPEN, contra stands | Owner call: create Course/Session/Habit services, or narrow the invariant |
| BUG-015 model integrity check inert (callers pass `""`) | MEDIUM | OPEN, **relevance confirmed**: today's `AI_SEED_MODEL` reseed also skipped verification (receiver `:57`); host-side sha256 was verified manually instead | Queued: thread expected hash through seed/import paths |
| BUG-016 `ai_suggestions` unbounded, cleanup never called | MEDIUM | OPEN (live count 12, in gold) | Queued: retention policy mirroring `ai_history` (keep last 100) |
| BUG-017 documented cleartext LAN endpoint cannot work + warning missing | MEDIUM | OPEN, contra stands | Owner call: drop the documented capability or implement it |
| BUG-018 WebRemote cleartext wildcard destructive LAN API | HIGH | OPEN, mitigations re-verified as stated | Owner call: accept as opt-in risk, or harden (bind LAN address, TLS, throttle, per-source limits) |
| BUG-019 `retryMax` dead field, no retry | LOW | OPEN | Queued: implement or drop column |
| BUG-020 `ModelFetcher` never fetches a model | LOW | OPEN (name only; no downloader exists — today's host-side curl was the de-facto downloader, recipe in TEST_REPORT) | Queued: rename |
| BUG-023 Habits screen double title | LOW | OPEN | Queued: delete one line |

---

## New Phase-1 findings (found while executing 1.3/1.4)

| ID | Severity | Finding | Evidence | Needs next |
|----|----------|---------|----------|------------|
| BUG-024 | HIGH | `tooling/pretest_backup.sh` protects `databases/` only — the `connectedAndroidTest` uninstall wiped the owner's 1.6 GB on-device model (`files/models/`), twice in effect (Oct 8 run + Oct 13 bench rerun) | `files/models/` empty after both runs; `du` 15K vs 1.6 GB before; model row left READY (→ BUG-025) | Queued: extend the script to snapshot `files/` (or refuse connected runs while a model is seeded); until then every instrumented window must budget a re-seed |
| BUG-025 | MEDIUM | `ai_local_model` READY row goes stale: uninstall wipes the file, gold restore brings the READY row back, local AI is broken with no warning | device row `('qwen15b.task','READY',1597913616)` with empty `files/models/` on 2026-10-13 | Queued: startup integrity check (file exists + size) → mark MISSING, prompt re-seed |
| BUG-026 | MEDIUM | `BackupDebugReceiver` KDoc overclaims: `/sdcard/Download/...` raw read fails `EACCES` on API 36 — restore only works via app-private path | logcat `HamdarsRestore: read failed … EACCES`, then success via `files/restore-gold.json` | Queued: one-line doc fix in the receiver KDoc |
| BUG-027 | LOW | `/tmp`-based safety backups die on reboot (machine reboot Oct 8→13 wiped `/tmp/bug001` and `/tmp/hamdars-pretest/`) | `ls /tmp`, uptime 34 min; host gold in `recovery/` survived | Queued: mirror pretest backups into gitignored `recovery/db/` |
| BUG-028 | LOW | `ModelBenchTest` default `/data/local/tmp` scan returns nothing on API 36 (`listFiles()` null from test UID); explicit `-e models <path>` works (15/15 green, 20/20 prompts, 19 valid) | two connected runs 2026-10-13; evidence `test-evidence/bench_qwen15b_20261013.txt` | Queued: filesDir fallback or documented `-e models` recipe; `/data/local/tmp/qwen15b.task` intentionally left on device for reproducibility |

## Incidents (not code bugs — recorded so the history is honest)

- **2026-10-08 instrumented window:** first connected run uninstalled the app;
  `restore-if-wiped` restored the DB exactly, but `files/models/` (owner's
  1.6 GB model) was wiped and only re-seeded on 2026-10-13 after a fresh
  HuggingFace download (sha256 `8d867a7c…`, byte-exact). Owner's AI history
  rows were never at risk (they live in the DB).
- **2026-10-08 → 2026-10-13 inter-session:** the app was uninstalled on the
  device by an unknown party (firstInstallTime reset; owner's answer 2026-10-13:
  "nothing lost"). Gold `recovery/backup/hamdars-backup-2026-10-08.json`
  re-imported via `DEBUG_RESTORE`: GOLD-EXACT on all tables except chellehs
  8→10 (launch-growth, same class as BUG-005).
- **2026-10-13:** host `/tmp` wiped by machine reboot — no owner data lost
  (repo artifacts persist), but the in-flight safety backup died with it.
  Lesson captured as BUG-027.

## Owner calls outstanding (from triage — for the wrap report)

1. BUG-002 planner-button wording; 2. BUG-014 invariant vs services;
3. BUG-017 cleartext capability keep/drop; 4. BUG-018 harden/accept.
Plus Phase-1 items 1.8 (AI key cleanup — needs device unlock) and 1.9
(gateway key — owner pastes key), both still pending.
