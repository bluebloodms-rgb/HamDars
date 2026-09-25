# INTEGRATION_REPORT.md — merging the two HamDars lineages

Date: 2026-09-25 · owner decision: **local `master` is canonical for all code**;
`origin/master` (`ec89960`) is preserved for its history and unique documentation.

## 1. Root cause of the fork (one paragraph)

The two lineages never shared a working session. This worktree
(`/home/mohammad/Desktop/HamDars`) committed four days of work — security
Parts A–D, vocab V1, design D0–D4 — on **2026-09-20/21** and **never pushed
it**; its last local commit before the split window is `bb9b28c` (09-21 13:40).
On **2026-09-25 05:54** a *separate* cold-start recovery session began from the
last commit that had ever reached the remote (`433748b`, 09-17) and ran in a
different home directory — its notes record `ANDROID_HOME=/home/alireza/opt/
android-sdk` while referencing this machine's JDK path, so it was a different
account or machine entirely. That session produced 8 commits (recovery R0–R5,
SPEC A-V1 vocab, SPEC B passphrase) and pushed them to `origin/master`. Neither
side ever fetched, so when this session tried to push its now-36 commits the
push was rejected as non-fast-forward. **The hole is procedural, not
technical: sessions ran without a pull at start or a push at end, on two
different machines, against one remote.** The fix is the AGENTS.md rule added
in Step 5.

## 2. Step 0 — the owner's data was NOT on this machine

The gold backup and the pulled phone DB were gitignored in the recovery
lineage, so they were never pushed. Searched: `find / -xdev -name
"hamdars-backup*.json"`, all three `~/Desktop/HamDars*` directories
(`HamDars` = this worktree, `hamdars2` = a lone `REBUILD.md`, `HAMDARS` = an
old non-git Sep-19/20 snapshot) — **no `recovery/` directory and no gold JSON
anywhere on this filesystem.**

**They were on the phone**, exactly where the recovery note said the app had
written them: `/sdcard/Download/HamDars/hamdars-backup-2026-09-25.json`. Pulled
*before any git operation* into `recovery/backup/` (now gitignored), with two
older exports (`2026-09-18`, `2026-09-11 (4)`) and the current phone DB in
`recovery/db/` kept as extra insurance. Contents confirmed against the
recovery note:

| Table | Gold JSON |
|---|---|
| courses | 2 — «الکترونیک ۱» (عرب), «سیستم های تصویرگر» (غفاری) |
| sessions | 4 — two lectures each, rooms ۲۰۲ / ۲۱۴ |
| tasks | 1 — «خواندن مباحث الک ۱», due 2026-09-27T16:00 |
| vocab_decks | 2 — both «انگلیسی», 0 cards |
| everything else | 0 rows |

## 3. Classification of the 8 remote-only commits

| Remote commit | Content | Classification |
|---|---|---|
| `567a772` | cold-start recovery TODO | **KEEP** (doc) |
| `572baf8` | R0: APK+JSON+DB pulled, notes, gitignore | **KEEP** (doc; binaries stay untracked) |
| `f7adcb4` | R1 env fixed, R2 logged, AGENTS.md recreated | **KEEP** (doc) |
| `2857c6d` | R3 verified, R4 report, version-trap deferral | **KEEP** (doc) |
| `f299a7e` | SPEC A vocab plan | **KEEP** (doc) |
| `57fe736` | SPEC B plan | **KEEP** (doc) |
| `ac56e33` | SPEC A-V1 vocab + SPEC B1 passphrase | **SUPERSEDED** (local did both) |
| `ec89960` | SPEC B hardening + MigrationTest 5-6 | **SUPERSEDED** (local's P0 supersedes) |

## 4. Vocab ground-truth comparison (the thing that could have gone wrong)

The remote lineage built its vocab module in the worktree that had the pulled
phone DB, so its schema claims deserve suspicion. Checked field by field:

**Entities — identical.** Both define `vocab_decks(id, name, courseId?, habitId?,
dailyNewLimit, dailyReviewLimit, createdAt)`, `vocab_cards(deckId, front, back,
example?, ease, intervalDays, reps, lapses, dueEpochDay?, lastReviewedAt?,
suspended, createdAt)`, `vocab_review_logs(cardId, rating, reviewedAt,
prevIntervalDays, newIntervalDays)`. Only difference: local gives
`createdAt` a default (`= 0`), remote does not. **Local wins.**

**Backup v6 keys — identical.** Both export/import `vocab_decks`,
`vocab_cards`, `vocab_review_logs` with the same entity classes; both run the
same orphan-card FK sanity check. **Local wins.**

**Gold JSON compatibility — verified against the file itself.** The gold
`vocab_decks` entries are `{id, name, createdAt, dailyNewLimit,
dailyReviewLimit}` — every field present in local's `VocabDeck`, and Gson
absent-field defaults cover anything older. Course/session/task fields
(`importance`, `difficulty`, `volumePages`, `credits`, `color`, `professor`,
`dayOfWeek`, `startMinute`, `endMinute`, `location`, `type`, `dueAt`,
`estimateMinutes`, `priority`, `status`) all match local's entities. **No
importer change needed.**

## 5. The one concrete remote advantage (ported as a follow-up)

Remote ships `VocabServiceTest` (10 cases) that exercises **service-level**
invariants local's unit tests do not reach. Local covers the pure pieces
(`BulkParserTest` 9, `SrsQueueTest` 8, `Sm2SchedulerTest` 9) and the device
round-trip (`VocabBackupTest`, `VocabQueuePerfTest`), but not:

- leech flagging on the 8th lapse
- review cap emptying the queue
- grade writing card **and** log atomically
- suspend excluding / unsuspend requeueing today
- deck delete cascading to cards and logs
- fake-clock rollover across Jalali leap Esfand 30
- addCard validation and defaults

Local's `VocabService` (in `service/`) is a superset of remote's (in `vocab/`)
— it adds `createDeck/updateDeck/deckById/allDecks/updateCardTexts/
setSuspended/deleteCard` — so these cases are ported onto local's API as a
separate commit after the merge, not as a wholesale file swap.

Remote's other two test files need no port: `VocabPasteParserTest` duplicates
local's `BulkParserTest`, and `BackupVocabTest` is the JVM twin of local's
`VocabBackupTest` (androidTest).

## 6. Resolution policy used

- `app/src/**` — **local wins** everywhere (strictly more evolved: design
  D0–D7 on top, corrected P0, 266 tests vs remote's 217).
- Files only on remote (`RECOVERY_REPORT.md`, `recovery/RECOVERY_NOTES.md`) —
  **remote's, taken.**
- Docs modified on both (`docs/TODO.md`, `REBUILD.md`, `TEST_REPORT.md`,
  `AGENTS.md`, `.gitignore`, `gradle.properties`) — **union**, local's status
  wins where they disagree, remote's recovery history preserved.
- Build files / manifest — local wins.
- **No `-X ours` / `-X theirs` anywhere.**
