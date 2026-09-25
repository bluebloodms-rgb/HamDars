# RECOVERY_REPORT — cold-start recovery (2026-09-25)

Remote HEAD recovered: `433748b` (2026-09-19, study-plan attributes).
Local recovery commits on top: `567a772` (TODO), `572baf8` (R0),
`f7adcb4` (R1/R2/AGENTS.md). Working dir:
`~/Desktop/HamDars/HamDars`, branch `master`, in sync with origin except the
3 local recovery commits (to be pushed at session end).

## Verification results
- `:app:testDebugUnitTest`: BUILD SUCCESSFUL, **163/163 green**, 0 failures/errors.
  Note: the brief's "234 green" figure matches no repo state — the tree at
  `433748b` contains exactly 163 `@Test` annotations (26 files). Recorded as
  unverified; NOT treated as missing tests.
- `:app:assembleDebug`: BUILD SUCCESSFUL (3m56s).
- `tooling/audit_strings.py`: exit 0.
- Device SM-A546E / Android 16 confirmed; R0 gate PASSED and committed
  (`recovery/RECOVERY_NOTES.md`): APK + gold JSON (backup v6) + DB + prefs
  pulled; `files/models/` empty on device.

## VERSION TRAP — chosen path (owner-directed, 2026-09-25)
- Gold JSON is backup **version 6** (phone app built newer than repo).
- Recovered `BackupService` (`service/BackupService.kt:43-44,218-222`):
  `BACKUP_VERSION = 5`, and `parseRoot` throws
  `«نسخه فایل پشتیبان پشتیبانی نمی‌شود (نسخه 6)»` for any v6 file —
  clean reject BEFORE any parse/insert (no partial-import risk, verified by
  code inspection; no on-device attempt made).
- DECISION: JSON was NOT hand-edited, nothing forced. Full on-device restore
  (R3.3) is DEFERRED until the vocabulary module (schema v6 + backup v6) is
  rebuilt — its spec arrives next. The OLD app stays installed and usable
  until then; the vocab rebuild's install will force the uninstall anyway,
  at which point v6 import works and the gold JSON restores cleanly.
- R3.3 in `docs/TODO.md` marked deferred with this reason.

## SURVIVED (in repo at 433748b, verified by code + device UI)
4-tab+calendar nav (Today/Timetable/Tasks/Calendar/More), courses + sessions
+ 3cr auto-pair + credits, tasks + types incl. EXAM + Jalali مهلت, fixed
blocks, habits, Chelleh engine + wizard + grace/nudge, deterministic
AutoPlanner + studyWeight, Pomodoro FGS + monotonic clock, weekly report,
JSON backup/restore (v5), AI ladder (NONE/LOCAL/REMOTE, rule floor incl.
dueAt, HttpURLConnection remote, no-follow-redirects, consent gate,
HISTORY_KEEP=100), WebRemote base (`:51216`, Bearer token, SPA),
calendar/EXAM support (9bc67a8), study-plan attributes (HEAD), onboarding +
coach marks, BatteryRow whitelist status + deep-link (B4, no unit test),
`audit_strings.py`, room schemas 1–5.json.

## MISSING (on phone / in brief, absent from repo)
1. **Vocabulary/SRS module** — CONFIRMED LOST: phone DB v6 has
   `vocab_cards/decks/review_logs`, repo has zero `vocab` references and
   stops at 5.json. Data fragment survived: 2 decks («انگلیسی» ×2, 0 cards)
   inside the gold JSON. Needs full re-spec (entities, MIGRATION_5_6,
   DAO, UI «واژگان», backup v6 incl. vocab_* keys).
2. **WebRemote hardening + user passphrase + lockout** — no
   passphrase/lockout strings in repo webremote code or screen; phone state
   unverifiable (Keystore-backed, not in backup). Treat as lost, needs spec.
3. **Quality-fix items 1–4** (lighter local model / adviseStudy token limits /
   backup fixtures v1–v4 / reboot verification) — no evidence in repo.
4. **Docs**: `STATUS_FOR_REVIEW.md` absent; `HANDOFF.md` still full-length;
   REBUILD.md missing R5-item-10 additions (dep table already in §2.1 —
   verify, plus backup-compat matrix, threat model, open decisions).
5. **R5 sub-items open**: 3xx Persian error + mock-301 test (no 3xx mapping,
   no test); battery status-mapping unit test + screenshots; ai_history
   dedicated prune-to-100 test (mechanism exists, assertion missing);
   release receiver-inertness check.
- Full UI redesign: no evidence of start (was owner-gated) — not counted lost.

## VERDICT
Repo recovered to its last pushed state and verified green. Exactly one
shipped schema generation (v6/vocab) plus the WebRemote-passphrase feature
and assorted fixes/docs never reached origin. No re-implementation started —
awaiting the owner's vocab spec (and passphrase spec if it differs from R5 P0).
Next: push recovery commits, then stop.
