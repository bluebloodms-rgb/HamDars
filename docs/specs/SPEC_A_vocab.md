# SPEC A — Vocabulary / SRS module (V1–V4)

> **Status: superseded in part by shipped D4 work.**
> This is the original SPEC A text, filed verbatim as the canonical record.
> The local lineage implemented V1 plus substantial parts of V2 and V3 in the
> D4 design pass (commit `4ce13e1`, 2026-09-21) before this spec text was ever
> filed. Where the spec below and the shipped code differ, **the shipped code
> stands** unless it violates an explicit rule. Known divergences are listed in
> `docs/TODO.md` (SPEC A) and `INTEGRATION_REPORT.md` §4–5.
> Filed 2026-09-26 as Step 0 gate 3 of the V2–V4 continuation.

--- BEGIN SPEC A ---

Mission: Anki-style spaced-repetition vocabulary module inside HamDars: the user
enters words themselves (single or bulk paste) and reviews daily. Fully offline,
Persian RTL, no new navigation tab, no new dependencies. Behavioral reference:
Anki (open source) — study, never copy (copyleft; check LICENSEs).

Locked decisions:
- Algorithm: SM-2 (Anki-flavored), day granularity (epoch day), no fuzz in MVP;
  pure Kotlin behind SrsScheduler for a future FSRS drop-in.
- Single card-creation path: VocabService.addCard; all DB access off the UI
  thread; AppClock/JalaliDate for all date logic.
- Entry points: More -> Vocabulary + a Today card only when cards are due. No tab.
- v2 (record in REBUILD.md only): audio/images/cloze, shared decks, AnkiWeb sync,
  .apkg, reverse cards, AI in this module.

Schema (v5->v6, shipped): vocab_decks / vocab_cards / vocab_review_logs as
implemented — phone DB was ground truth; field names identical in both lineages.

Scheduler (shipped, locked by golden tests): ease init 2.5, cap 365, floor 1.3;
Again q2: lapse + ease -0.2, requeue same session; Hard q3: max(1, prev*1.2);
Good q4: rep1->1, rep2->6, later prev*ease; Easy q5: rep1->3, later prev*ease*1.3;
SM-2 ease for q>=3: max(1.3, ease + 0.1 - (5-q)*(0.08+(5-q)*0.02)); leech at
lapses >= 8.

VocabService (shipped): per-deck session queue (due oldest-first + new by
createdAt, capped by dailyNewLimit/dailyReviewLimit), grading state+log in one
transaction, Again requeues, suspend/unsuspend, deck cascade delete, bulk paste
(front,back / = / - / TAB, auto-detect, preview, invalid lines numbered).

V2 — Management UI: deck list + empty state; deck page with counters (due/new
remaining/reviewed today), search, card list (edit/suspend/delete), single add
sheet, bulk-add sheet with preview; per-string bidi.
V3 — Review session + integrations: full-screen flashcard, flip, four buttons
with interval previews, Again requeue, progress + end summary; Today card with
deck picker; StudyLog at session end (deck courseId, «بدون درس» row in
WeeklyReport if none); habit chip if deck.habitId (one-tap, never automatic;
QUANTITY «کارت» shows count); nightly reminder 21:30, `vocab` channel, only if
due>0 and no log today, boot-safe via scheduleAll; Settings «واژگان» group:
reminder time + «افزودن مرور روزانه به برنامه» -> 15-min «مرور لغت» FixedBlock.
V4 — Polish: leech badge on rows + rewrite suggestion; deck stats (30-day
retention, streak, 7-day forecast); CSV export/import (UTF-8 BOM, round-trip
test); FSRS evaluation note in TEST_REPORT; 10k cards queue < 50ms.
Acceptance: daily loop on device (paste -> review -> tomorrow due -> report
minutes -> habit chip -> backup roundtrip); all tests green; reminder verified
(fake clock + dumpsys) incl. Jalali leap; no crashes in module monkey; TERMINOLOGY
updated; empty module -> app unchanged.

--- END SPEC A ---
