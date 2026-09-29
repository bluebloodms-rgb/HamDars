# tooling/

Scripts that guard the repo. Each is runnable offline and none of them may be
"fixed" by deleting the check.

## `verify.sh`

**Run this before saying "pushed".** The pre-push gate.

```bash
bash tooling/verify.sh
```

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green — `audit_strings.py` and
`testDebugUnitTest --offline` — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while `.gitignore` was
excluding `tooling/*`, so a fresh clone had claims nobody could re-run.

It is itself on that list, so the gate cannot pass while the gate is untracked.

## `audit_strings.py`
§14.6 string audit — Arabic leakage (`ي ك ة أ إ ؤ`) and Persian orthography
problems across `app/src/main`, `app/src/debug` and `app/src/readme`. **Exit 0 is
required before every commit.** Also bans transliterated jargon («کارت فلش»,
«مجدد», «دک» as a word) and asserts canonical terms are still present, so a
rename cannot silently drop a concept from the UI.

```bash
python3 tooling/audit_strings.py
```

## 
**Run this before saying "pushed".** The pre-push gate.

== 1. deliverable tooling is tracked, not just present ==
  tooling/audit_strings.py                             tracked
  tooling/pretest_backup.sh                            tracked
  tooling/gen_status.sh                                tracked
  tooling/selfcheck_seed.py                            tracked
  tooling/check_16kb_alignment.py                      tracked
  tooling/render_mockups.py                            tracked
  tooling/fontscale_sweep.py                           tracked
  tooling/verify.sh                                    FAIL — NOT TRACKED — claims cite it but a clone cannot run it

== 2. the scripts are valid and runnable ==
  tooling/audit_strings.py                             parses
  tooling/selfcheck_seed.py                            parses
  tooling/check_16kb_alignment.py                      parses
  tooling/render_mockups.py                            parses
  tooling/fontscale_sweep.py                           parses
  tooling/gen_status.sh                                bash -n ok
  tooling/pretest_backup.sh                            bash -n ok
  tooling/verify.sh                                    bash -n ok
  tooling/jdk-*/                                       bundled JDK present

== 3. the two pre-push gates ==
  audit_strings.py                                     exit 0
  testDebugUnitTest --offline                          green (613 tests, 0 failures)

verify: FAIL — see above.

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green —  and
 — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while  was
excluding , so a fresh clone had claims nobody could re-run.

## `gen_status.sh`
Regenerates `STATUS_FOR_REVIEW.md` from the build files, the device and the last
test run. **Sections 1, 2 and 5 are computed; sections 3, 4 and 6 are preserved
verbatim** so regeneration cannot drop a human judgement call or a handover note.

```bash
bash tooling/gen_status.sh              # write
bash tooling/gen_status.sh --print      # dry run
bash tooling/gen_status.sh --self-check # idempotent + lossless, touches nothing
```

`--self-check` exists because this script has destroyed real content **twice** —
once overwriting the file with `>` and eating the design-phase-3 handover, once
dropping a section's last line when its following header was absent. Both times it
reported success. It now proves four properties on a scratch copy: two consecutive
runs are byte-identical once the volatile `Generated:` header is masked; a sentinel
seeded into each human-owned section survives a regenerate; a placeholder-only
section is replaced rather than preserved; and nothing leaks into the real file.
`selfcheck_seed.py` is its helper, kept separate so the shell needs no nested
heredoc — a quoting accident there produced a file that parsed in one shell and not
another.

## 
**Run this before saying "pushed".** The pre-push gate.

== 1. deliverable tooling is tracked, not just present ==
  tooling/audit_strings.py                             tracked
  tooling/pretest_backup.sh                            tracked
  tooling/gen_status.sh                                tracked
  tooling/selfcheck_seed.py                            tracked
  tooling/check_16kb_alignment.py                      tracked
  tooling/render_mockups.py                            tracked
  tooling/fontscale_sweep.py                           tracked
  tooling/verify.sh                                    FAIL — NOT TRACKED — claims cite it but a clone cannot run it

== 2. the scripts are valid and runnable ==
  tooling/audit_strings.py                             parses
  tooling/selfcheck_seed.py                            parses
  tooling/check_16kb_alignment.py                      parses
  tooling/render_mockups.py                            parses
  tooling/fontscale_sweep.py                           parses
  tooling/gen_status.sh                                bash -n ok
  tooling/pretest_backup.sh                            bash -n ok
  tooling/verify.sh                                    bash -n ok
  tooling/jdk-*/                                       bundled JDK present

== 3. the two pre-push gates ==
  audit_strings.py                                     exit 0
  testDebugUnitTest --offline                          green (613 tests, 0 failures)

verify: FAIL — see above.

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green —  and
 — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while  was
excluding , so a fresh clone had claims nobody could re-run.

## `render_mockups.py`
Renders the design package's mockups into `docs/design/reference/` as PNGs — the
reference set the per-screen implementation loop compares against.

```bash
python3 tooling/render_mockups.py            # all mockups
python3 tooling/render_mockups.py --scale 3  # sharper
```

**Why "render tall, trim to content" is the whole design of this script.** A first
attempt used one fixed window height and it *silently cropped* the mockups whose
frames are stacked vertically rather than side by side — `19-ai-settings.html` lost
its entire «رفتار» group, and the resulting PNG did not look obviously wrong. A
reference set that quietly omits part of a screen is worse than no reference set,
because it looks authoritative. So the script renders at a generous height and then
trims the uniform page background, which crops to the real content whatever the
layout was. Output sizes now differ correctly: ~1884×1948 for side-by-side frames,
3699–4049 for stacked ones.

Both themes are in every PNG, because each mockup already carries its light and dark
frames together.

## 
**Run this before saying "pushed".** The pre-push gate.

== 1. deliverable tooling is tracked, not just present ==
  tooling/audit_strings.py                             tracked
  tooling/pretest_backup.sh                            tracked
  tooling/gen_status.sh                                tracked
  tooling/selfcheck_seed.py                            tracked
  tooling/check_16kb_alignment.py                      tracked
  tooling/render_mockups.py                            tracked
  tooling/fontscale_sweep.py                           tracked
  tooling/verify.sh                                    FAIL — NOT TRACKED — claims cite it but a clone cannot run it

== 2. the scripts are valid and runnable ==
  tooling/audit_strings.py                             parses
  tooling/selfcheck_seed.py                            parses
  tooling/check_16kb_alignment.py                      parses
  tooling/render_mockups.py                            parses
  tooling/fontscale_sweep.py                           parses
  tooling/gen_status.sh                                bash -n ok
  tooling/pretest_backup.sh                            bash -n ok
  tooling/verify.sh                                    bash -n ok
  tooling/jdk-*/                                       bundled JDK present

== 3. the two pre-push gates ==
  audit_strings.py                                     exit 0
  testDebugUnitTest --offline                          green (613 tests, 0 failures)

verify: FAIL — see above.

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green —  and
 — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while  was
excluding , so a fresh clone had claims nobody could re-run.

## `check_16kb_alignment.py`
Verifies every **uncompressed** `.so` in an APK is 16 KB-page aligned (B17).

```bash
python3 tooling/check_16kb_alignment.py app/build/outputs/apk/release/app-release.apk
```

`unzip -v` is **not** a substitute: it prints the offset of the *local file header*,
not of the file's data, and AGP aligns the data by padding the extra field. On the
fixed build the header reads 19468094 (`%16384 = 10950`, "NOT ALIGNED") while the
data sits at 19480576 (`%16384 = 0`, ALIGNED) after a 12408-byte extra-field pad.
This script computes the data offset straight from the zip structure — the same
quantity the platform's installer checks — and needs no build-tools that understand
`zipalign -P 16` (only 34.0.0 is installed, which predates the flag).

## 
**Run this before saying "pushed".** The pre-push gate.

== 1. deliverable tooling is tracked, not just present ==
  tooling/audit_strings.py                             tracked
  tooling/pretest_backup.sh                            tracked
  tooling/gen_status.sh                                tracked
  tooling/selfcheck_seed.py                            tracked
  tooling/check_16kb_alignment.py                      tracked
  tooling/render_mockups.py                            tracked
  tooling/fontscale_sweep.py                           tracked
  tooling/verify.sh                                    FAIL — NOT TRACKED — claims cite it but a clone cannot run it

== 2. the scripts are valid and runnable ==
  tooling/audit_strings.py                             parses
  tooling/selfcheck_seed.py                            parses
  tooling/check_16kb_alignment.py                      parses
  tooling/render_mockups.py                            parses
  tooling/fontscale_sweep.py                           parses
  tooling/gen_status.sh                                bash -n ok
  tooling/pretest_backup.sh                            bash -n ok
  tooling/verify.sh                                    bash -n ok
  tooling/jdk-*/                                       bundled JDK present

== 3. the two pre-push gates ==
  audit_strings.py                                     exit 0
  testDebugUnitTest --offline                          green (613 tests, 0 failures)

verify: FAIL — see above.

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green —  and
 — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while  was
excluding , so a fresh clone had claims nobody could re-run.

## `pretest_backup.sh`
Backup and restore guard for anything that can touch the owner's real data.
`connectedAndroidTest` uninstalls the app and has wiped real data twice.

```bash
bash tooling/pretest_backup.sh backup
bash tooling/pretest_backup.sh restore-if-wiped <dir>
bash tooling/pretest_backup.sh selftest     # proves intact/emptied/missing, no device
```

The comparison is a **row-count digest** of the 15 user tables, not file existence,
so a run that leaves a valid-but-EMPTY database is treated as a wipe.

## 
**Run this before saying "pushed".** The pre-push gate.

== 1. deliverable tooling is tracked, not just present ==
  tooling/audit_strings.py                             tracked
  tooling/pretest_backup.sh                            tracked
  tooling/gen_status.sh                                tracked
  tooling/selfcheck_seed.py                            tracked
  tooling/check_16kb_alignment.py                      tracked
  tooling/render_mockups.py                            tracked
  tooling/fontscale_sweep.py                           tracked
  tooling/verify.sh                                    FAIL — NOT TRACKED — claims cite it but a clone cannot run it

== 2. the scripts are valid and runnable ==
  tooling/audit_strings.py                             parses
  tooling/selfcheck_seed.py                            parses
  tooling/check_16kb_alignment.py                      parses
  tooling/render_mockups.py                            parses
  tooling/fontscale_sweep.py                           parses
  tooling/gen_status.sh                                bash -n ok
  tooling/pretest_backup.sh                            bash -n ok
  tooling/verify.sh                                    bash -n ok
  tooling/jdk-*/                                       bundled JDK present

== 3. the two pre-push gates ==
  audit_strings.py                                     exit 0
  testDebugUnitTest --offline                          green (613 tests, 0 failures)

verify: FAIL — see above.

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green —  and
 — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while  was
excluding , so a fresh clone had claims nobody could re-run.

## `webremote/`, `mock_openai.py`, `jdk-17.0.20.1+1/`
Support assets, a throwaway mock gateway, and the bundled JDK that makes
`--offline` builds possible without a system JDK.

## 
**Run this before saying "pushed".** The pre-push gate.

== 1. deliverable tooling is tracked, not just present ==
  tooling/audit_strings.py                             tracked
  tooling/pretest_backup.sh                            tracked
  tooling/gen_status.sh                                tracked
  tooling/selfcheck_seed.py                            tracked
  tooling/check_16kb_alignment.py                      tracked
  tooling/render_mockups.py                            tracked
  tooling/fontscale_sweep.py                           tracked
  tooling/verify.sh                                    FAIL — NOT TRACKED — claims cite it but a clone cannot run it

== 2. the scripts are valid and runnable ==
  tooling/audit_strings.py                             parses
  tooling/selfcheck_seed.py                            parses
  tooling/check_16kb_alignment.py                      parses
  tooling/render_mockups.py                            parses
  tooling/fontscale_sweep.py                           parses
  tooling/gen_status.sh                                bash -n ok
  tooling/pretest_backup.sh                            bash -n ok
  tooling/verify.sh                                    bash -n ok
  tooling/jdk-*/                                       bundled JDK present

== 3. the two pre-push gates ==
  audit_strings.py                                     exit 0
  testDebugUnitTest --offline                          green (613 tests, 0 failures)

verify: FAIL — see above.

Asserts the three properties that would have caught the 2026-09-28 tooling incident:
the deliverable scripts are **tracked by git** (not merely present on disk), they
parse, and the two gates that must be green —  and
 — actually run green. Three verification scripts were
cited in commit messages as proof for committed decisions while  was
excluding , so a fresh clone had claims nobody could re-run.

## `fontscale_sweep.py`
Walks the app's tab roots at `fontScale 130%` (DESIGN_SPEC §11) and reports any
interactive control measured under 48dp, with a screenshot per screen.

```bash
python3 tooling/fontscale_sweep.py                 # 130%
python3 tooling/fontscale_sweep.py --scale 1.5     # larger
```

**Read its output as candidates, not verdicts.** `uiautomator dump` reports a node's
*clipped* bounds when a scroll viewport cuts it, and there is no API for the unclipped
size, so a clipped control and a genuinely short one are indistinguishable. Four
signatures were tried to work around this; each produced confident false positives — the
same More-screen row read 19.4dp, 10.3dp and 34.3dp on three runs and is 58.3dp in view.
So the tool samples several scroll positions, keeps the tallest height each control ever
reported, and prints the survivors as CANDIDATES to confirm against the screenshots. It
does **not** print PASS while any candidate is unresolved.
