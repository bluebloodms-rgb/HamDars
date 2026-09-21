# DESIGN_AUDIT.md — D8 self-critique log

> Rubric per screen: Hierarchy / Rhythm / Readability / Consistency /
> Interaction / Motion / Clutter / Feel, 0–5 with visual reasoning. Every
> score below 4 gets exactly one concrete fix. Max 3 critique→fix rounds
> per screen; misses that survive round 3 are recorded with reasons.
> Baseline captures: `test-evidence/design/baseline/` (dark theme, empty DB —
> populated states re-scored in D4).

## D0 baseline — Today (`baseline/today.png`)

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 3 | Two full-width plan buttons compete; no hero, no next-action | Single hero "Next" card; demote plan actions to text buttons |
| Rhythm | 3 | Button stack tight, then large uneven gaps between empty sections | 16/24 grid rhythm for section spacing |
| Readability | 4 | Good contrast, line-height holds | — |
| Consistency | 4 | Matches app patterns | — |
| Interaction | 3 | No visible pressed/loading states on plan buttons | Pressed states + shared-axis transitions |
| Motion | 2 | Instant tab switches, default fades | 200ms RTL-mirrored shared-axis + icon bounce |
| Clutter | 4 | Sparse (empty DB); populated state re-scored in D4 | — |
| Feel | 3 | Serviceable, not delightful | Greeting + hero card + warm surfaces |

## D0 baseline — Tasks (`baseline/tasks.png`)

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 3 | 9 filter chips dominate an empty list; content has no voice | Sticky group headers (overdue/today/week/later) replace the chip wall |
| Rhythm | 3 | Chip rows ragged, «سایر» orphaned on its own row | Single scrollable filter row or grouped sections |
| Readability | 4 | Chips legible, Persian digits correct | — |
| Consistency | 4 | Same chips/sheet language as forms | — |
| Interaction | 3 | No swipe action; selected-filter emphasis weak | Swipe-to-done + stronger selected state |
| Motion | 2 | Same default motion as everywhere | Catalog micro-interactions (check spring + strike 250ms) |
| Clutter | 2 | 9 chips + bar + empty art + FAB for zero tasks | Hide type filters when the list is empty |
| Feel | 3 | Generic green square, no warmth | Geometric float illustration + friendlier CTA |

## D0 baseline — Timetable (`baseline/timetable.png`)

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 3 | Title + void; no next class, no week context | Colored day headers + "now" line even when sparse |
| Rhythm | 3 | One blob of void between title and art | Tighter vertical rhythm, art sized to grid |
| Readability | 4 | CTA copy clear | — |
| Consistency | 3 | Empty art differs from Tasks' square | One HamEmptyState component everywhere (D3) |
| Interaction | 2 | No way to add a class from here | Inline CTA button in the empty state |
| Motion | 2 | Static | Gentle 4s float on the art |
| Clutter | 4 | Sparse | — |
| Feel | 2 | Void + generic square feels abandoned | Warm art + week strip presence |

## D0 baseline — More (`baseline/more.png`)

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Section headers carry the structure | — |
| Rhythm | 4 | Even row rhythm | — |
| Readability | 4 | Clear labels | — |
| Consistency | 4 | Same rows everywhere | — |
| Interaction | 3 | Text-only rows, no icons, small chevron targets | Same-weight Material Symbols per row, 48dp targets |
| Motion | 2 | Instant pushes | Shared-axis transitions |
| Clutter | 4 | One concept per row | — |
| Feel | 3 | Plain admin list | Icons + warm surfaces |

## D0 baseline — Pomodoro (`baseline/pomodoro.png`)

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Ring + timer + one start button read clearly | — |
| Rhythm | 3 | Ring crowded to top, dead void below | Center the composition, float controls near ring |
| Readability | 4 | Big tabular timer | — |
| Consistency | 3 | Full-width pill unlike FABs elsewhere | Floating controls per catalog |
| Interaction | 3 | No press/haptic feedback visible | Press spring + light haptic on start/pause |
| Motion | 2 | Static ring | Breathing ring + animated progress |
| Clutter | 4 | Focused | — |
| Feel | 3 | Functional timer | Warm ring + celebration on session end |

## D0 baseline — Task sheet (`baseline/tasksheet.png`)

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 3 | Six equal-weight groups compete; save is far from first field | Progressive disclosure; sticky save already OK |
| Rhythm | 4 | Even group spacing | — |
| Readability | 4 | Labels + inline errors read well | — |
| Consistency | 4 | FormKit language | — |
| Interaction | 4 | Steppers, chips, inline errors all present | — |
| Motion | 3 | Stock sheet animation | HamSheet slide+fade+scrim 280ms |
| Clutter | 2 | Everything visible at once; long scroll on small phones | «گزینه‌های بیشتر» expander for notes/advanced |
| Feel | 3 | Competent form | Radius 14 inputs + warm sheet surface |

## The 3 highest-impact fixes (drive D2–D4 order)

1. **One primary per screen** — hero Next card (Today), group headers over chip walls (Tasks), inline CTAs in empty states. Fixes Hierarchy + Clutter everywhere.
2. **Motion system** — shared-axis tabs, HamSheet spring, check/press/haptic catalog, remove-animations respected. Fixes Motion + Interaction everywhere.
3. **Empty states + filter discipline** — one geometric float-art component, filters hidden when empty. Fixes Feel + Clutter.

## D2 pilot — Tasks, v3 tokens (round 1 of 3)

Shots: `test-evidence/design/d2_tasks_light_empty.png`,
`d2_tasks_light_populated.png`, `d2_tasks_dark_populated.png`,
`d2_tasks_font130.png` (+ D0 `baseline/tasks.png` as before).
Scope was tokens-only (no layout): Spacing grid (6→8, 10→8/12),
CircleShape chips, tertiary/secondary-container ramp, priority dots on
roles, headline 26. Behavior unchanged (227/227 green).

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 3 | Chip wall still dominates; rows improved via ramp | D4: group headers replace filters |
| Rhythm | 4 | All gaps on the 4/8/12/16 grid now | — |
| Readability | 4 | Container pairs verified by eye (unit test lands in D7) | — |
| Consistency | 4 | Roles + full chips, no literals left in TasksScreen | — |
| Interaction | 3 | No new feedback yet | D5: check spring + strike + haptic |
| Motion | 3 | Unchanged stock motion | D5: shared-axis tabs, catalog |
| Clutter | 3 | Chip wall unchanged | D4: hide type filters when empty |
| Feel | 4 | Warm paper + working ramp read calmer than baseline | — |

Constraint (standing): Material Symbols needs a new artifact
(`material-icons-extended` is what's cached; offline build can't fetch
symbols). Kept Extended, used consistently; revisit when online. 130% font:
layout holds, no clipping (Tasks pilot).

## D3 — Component library (round 1, gallery-verified)

Shots: `test-evidence/design/components_gallery_{light,dark,dark_2,dark_3}.png`,
`components_hamsheet.png`. All 10 components render in both themes:
buttons (filled/tonal/text/icon × default/disabled/loading), chips, inputs
(default/helper/error), HamSheet demo (scrim + radius-28 + sticky actions),
rows, rings (۰/۲۵/۷۵/۱۰۰٪ Persian labels), skeletons, all 4 empty arts,
navbar preview. 227/227 green, audit 0, 0 FATAL.
Notes: gallery is debug-only (`BuildConfig.DEBUG` gate on route + More
entry; `buildConfig=true` added — zero behavior change). Gallery itself
skipped at 130% (debug-only; all user screens still get 130% in D4).
Theme broadcasts need an activity restart to apply — waited/restarted in
capture runs. Light_2/3 captures caught the dark theme mid-switch and were
honestly renamed dark_2/3.

## D4 — Today redesign (code landed; screenshots pending phone)

## D4 — Today redesign, continued (round-1 critique deferred)

Code landed in `4ce13e1` (VM: greeting/hero/week/vocab; HamCard hero,
tappable week strip, minute gutter, ramp, vocab card + picker; nav params
mirror the bottom-bar pattern). Round-1 screenshots + scoring PENDING —
phone dropped mid-capture; seeded JSON recipe kept at
/tmp/opencode/today_seed.json (recreate on the day).

## D4 — Tasks layout, round 1 of 3

Shots: `test-evidence/design/d4_tasks_light_grouped.png`,
`d4_tasks_dark_grouped.png`, `d4_tasks_font130.png`, `d4_tasks_swipe_done.png`
(+ D0 `baseline/tasks.png`, D2 `d2_tasks_*` as before).
VM: `RowUi.group` (OVERDUE/TODAY/WEEK/LATER/DONE via `WeeklyReportBuilder.weekRange`,
same relative order as the old sort). UI: sticky headers, compact rows
(course dot + type + chip one line), `SwipeDoneRow` (both directions,
primaryContainer + check; terracotta stays reserved for deletes), undo
snackbar («انجام شد» + «برگردان»). 227/227 green, audit 0, 0 FATAL.

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Headers carry the list; hero task is the overdue group | — |
| Rhythm | 4 | Grid spacing holds; headers breathe | — |
| Readability | 4 | Ramp pairs verified both themes | — |
| Consistency | 4 | Same ramp/chips as Today; no literals | — |
| Interaction | 4 | Swipe + undo verified live; 48dp targets | — |
| Motion | 3 | Stock swipe/spring; catalog micro-motion is D5 | D5 |
| Clutter | 3 | Chip wall still shows for 4 tasks | D4 round 2: hide type filters when list is short/empty |
| Feel | 4 | Grouped + warm + working undo reads calm | — |

Round-1 bug found and fixed same session: `SwipeToDismissBox`
background bled full-width behind every row (transparent row content) —
rows now paint `background` first. Verified in `d4_tasks_light_grouped`
rerecapture. Checkbox states confirmed via dump (`checked=false`).
130%: wraps without clipping (tab labels go two-line — acceptable).
Seed data wiped after (empty restore), theme back to system.

## D4 — Timetable, round 1 of 3

Shots: `test-evidence/design/d4_timetable_light.png`,
`d4_timetable_dark.png`, `d4_timetable_font130.png` (+ D0
`baseline/timetable.png` as before). Seed: 2 overlapping Monday classes
(14:00–15:30 + 15:00–16:00 LAB) to exercise banner + outlines + now-line.
VM gains `nowMinute`/`todayDow` (AppClock — same data flow, no new logic).

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Banner → today pill → blocks reads top-down | — |
| Rhythm | 4 | Grid + S4/S2 spacing; 20dp block radius consistent | — |
| Readability | 4 | Gutter digits + block times legible both themes | — |
| Consistency | 4 | Same ramp roles as Tasks/Today; no literals | — |
| Interaction | 3 | Tap/long-press unchanged; now-line is display-only | D5: press spring on blocks |
| Motion | 3 | Now-line pulses; tab/sheet motion is D5 | D5 |
| Clutter | 4 | Focused grid | — |
| Feel | 4 | Today pill + now-line make it feel alive vs the void | — |

Notes: gutter labels clip slightly at the screen edge (pre-existing;
round-2 candidate). `StrokeWidth` tokens added (Hairline 1dp/Thick 3dp —
new values enter token files first, per rules). Grid geometry
(HOUR_DP/column widths) kept as layout constants, documented. Seed wiped
after, theme back to system, 0 FATAL.

## D4 — Today redesign, round 1 of 3 (shot-verified)

Shots: `test-evidence/design/d4_today_light_populated.png`,
`d4_today_dark_populated.png`, `d4_today_font130.png` (+ D0
`baseline/today.png` as before). Seed: course + Monday 22:00 class + overdue/
today tasks + habit (wiped after; theme back to system; 0 FATAL).

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Hero dominates; one glance = next class | — |
| Rhythm | 4 | S4/S3/S2 grid holds | — |
| Readability | 4 | Display numerals + ramp legible both themes | — |
| Consistency | 4 | Same ramp/chips/cards as Tasks | — |
| Interaction | 3 | Hero/strip taps work, no press feedback yet | D5 catalog |
| Motion | 3 | Stock motion | D5 catalog |
| Clutter | 4 | Greeting, strip, hero, planner, timeline, deadlines, habits = 7 max | — |
| Feel | 4 | Greeting + hero + warm paper vs baseline 3 | — |

## D4 — More/Settings, round 1 of 3

Shots: `test-evidence/design/d4_more_light.png`,
`d4_more_light_2.png`, `d4_more_dark.png`, `d4_settings_light.png`.
More rows → `HamListRow` (48dp+, divider, ‹ chevron) with same-weight
Material Symbols… (icons-extended, single consistent set) per row;
Settings paddings → grid, offsets field → `HamInput`, number fields on
radius-14. 227/227 green, audit 0, 0 FATAL.

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Sections + icons scan cleanly | — |
| Rhythm | 4 | Even 48dp rows | — |
| Readability | 4 | Labels + icons legible both themes | — |
| Consistency | 4 | Same rows/chevrons as deck picker; one icon set | — |
| Interaction | 4 | Full-row 48dp targets | — |
| Motion | 3 | Stock pushes | D5 shared-axis |
| Clutter | 4 | One concept per row | — |
| Feel | 4 | Icons lift it from admin list to app | — |

## D4 — Pomodoro, round 1 of 3

Shots: `test-evidence/design/d4_pomodoro_light.png`,
`d4_pomodoro_dark.png` (+ D0 `baseline/pomodoro.png` as before).
Ring replaced with `HamProgressRing` (240dp, 12dp stroke, display
countdown overlaid); controls are `HamButton` filled/tonal; spacing on
grid. Behavior identical (same progress math, same service calls).
227/227 green, audit 0, 0 FATAL.

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Ring + timer + one start button | — |
| Rhythm | 4 | Centered composition, S5 breathing room | — |
| Readability | 4 | Display timer both themes | — |
| Consistency | 4 | Ham ring/buttons like the rest | — |
| Interaction | 3 | No press/haptic yet | D5 catalog |
| Motion | 3 | Static ring | D5 breathing + celebration |
| Clutter | 5 | Single focus | — |
| Feel | 4 | Warm ring vs the old flat dial | — |

## D4 — Onboarding/Advisor/QuickAdd/Report alignment, round 1

Scope: token pass only (no layout): coach card radius → Sheet token;
QuickAdd/AI-settings/Report spacings → grid; report bars → radius-20.
Bug found live: single-max bar used `fillMaxWidth(1.0)`, crushing its own
label — now proportional `weight`. Verified in `d4_report_light.png`
(«فیزیک — ۷۵ دقیقه»). 227/227 green, audit 0, 0 FATAL. Seed wiped after.

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Unchanged structures | — |
| Rhythm | 4 | Grid spacing | — |
| Readability | 4 | Bar labels visible again | — |
| Consistency | 4 | Tokens, no literals in touched files | — |
| Interaction | 3 | Unchanged | D5 |
| Motion | 3 | Unchanged | D5 |
| Clutter | 4 | Unchanged | — |
| Feel | 3 | Same look, warmer tokens only | Full feel pass belongs to their D4 owners (report has none — accepted as-is) |

## D4 — Vocab deck list + review session, round 1 of 3 (Blossom-native)

New screens (Task 2 UI starts here, in Blossom — no old-style pass):
`ui/screens/vocab/` (list + review + VMs), routes `vocab` /
`vocab/review/{deckId}`, More entry «واژگان» (Translate icon).
Shots: `d4_vocab_list_light`, `d4_vocab_review_front/back/end`,
`d4_vocab_dark`, `d4_vocab_font130`, `d4_vocab_caughtup`.
Full on-device session: 3 cards flipped + graded Good → summary
(«۳ کارت • ۳ دقیقه • ۰ دوباره»); DB asserts: 3 logs (4,0,1),
intervals (1,1,1), StudyLog(VOCAB) written. Bidi verified (apple LTR,
سیب RTL, previews «خوب — ۱ روز»). 227/227 green, audit 0, 0 FATAL.

| Axis | Score | Reason | Fix (<4 only) |
|---|---|---|---|
| Hierarchy | 4 | Card + single action per step | — |
| Rhythm | 4 | Grid spacing | — |
| Readability | 4 | Bidi correct both directions | — |
| Consistency | 4 | Ham components throughout | — |
| Interaction | 4 | Flip + previews + progress verified live | — |
| Motion | 3 | Flip works; press/float catalog is D5 | D5 |
| Clutter | 4 | One card, one action | — |
| Feel | 4 | Focused study object | — |

Round-1 fix: exhausted-queue decks showed the wrong empty copy
(«دسته‌ای نیست» with a deck present) — now «همه مرورها تمام شد»
(`d4_vocab_caughtup`). Bulk add/search/deck settings stay Task 2 V2.
Seed wiped after, theme back to system.

## D5 — Motion pass, round 1 (measured, kept)

Wired: shared-axis tab transitions (200ms M3 easing, RTL-mirrored via
reading-start sign), tab icon bounce (0.85/380 spring), `HamTaskCheck`
(48dp, 0→1 spring + haptic), progressive title strike (250ms, verified
zoomed on-device after fixing an invisible `TextDecoration` attempt),
`HamHabitRing` (300ms fill + haptic, used on Today), `hamPress` (0.97 +
spring return + haptic, applied to `HamCard`), empty-state 4s/8dp float,
vocab rating haptics. Sheets keep M3 motion (280ms-class); dialogs are
all destructive-confirmations (kept per catalog).
Shots: `d5_tasks_check/d5_tasks_checked`, `d5_today_ring` (retaken after
the owner's call cleared the screen — no taps landed in the call UI),
strike zoom crops (before: no line; after: drawn line).
Profile (release, 10 tab switches): 287 frames, 4.18% janky, p50 8ms /
p90 19ms / p95 24ms / p99 65ms, 1 missed vsync — same envelope as the
Phase-A instant baseline (~1 first-composition frame per switch), so the
transitions STAY (cut-rule satisfied by measurement). Cold start 535ms.
227/227 green, audit 0, 0 FATAL. Seed wiped, theme reset.

## D6 — Golden paths (all five pass on device)

Seed: 1 habit + 1 task + 1 vocab deck (2 cards); wiped after; 0 FATAL.
(Timings include ~2s settle + dump/screencap overhead; true renders land
within one settle — cold start 535ms measured in D5.)

| Flow | Evidence | Time |
|---|---|---|
| Start day → habit check | `d6_flow_habit.png` (ring filled; hero deadline fallback + vocab card also visible — V1→D4 integration live) | ~2.5s tap-to-shot |
| Quick task add | `d6_flow_taskform.png` (form opens; cancelled, nothing written — Persian typing stays ADBKeyboard-only per §12.3) | ~4.5s FAB-to-form |
| Vocab review session | `d6_flow_vocab.png` (تمام شد! ۲ کارت • ۱ دقیقه) + prior d4 flip/rating/end shots | multi-step, each step <1 settle |
| Plan today | `d6_flow_plan.png` («چیده شد • ۲ بلاک», gutter chunks with actions) | ~4.5s tap-to-chunks |
| Weekly report | `d4_report_light.png` (bars + labels after the weight fix) | reuse |

Skeletons: Today gates on first emission (`dateText.isEmpty()`), vocab
review on a VM `loading` flag; gallery shows all skeleton states.
Loading is sub-second everywhere, so skeleton frames aren't capturable —
verified by code + gallery, recorded honestly.

## D7 — Full regression + accessibility (final)

- Full suite `--rerun-tasks`: **230/230** (227 + 3 AA contrast). Audit 0,
  AppClock grep 0. Debug + release builds green (29.3 MB R8).
- `TokenContrastTest`: all body pairs ≥4.5 both themes; light
  onSecondary ≥3.0 large-text-only (documented in Theme.kt + DESIGN_SYSTEM).
- Icons: decorative nulls kept (adjacent text labels); GuideScreen back
  arrow gained «برگشت»; Ham icon buttons take Persian descriptions.
- Targets: Ham components 48dp (chips gained 48dp min-height); stock M3
  buttons/chips documented as platform-standard.
- Regression: 5-tab smoke on device, 0 FATAL, pid stable.
- Residual literals: SlideArtView canvas geometry is artwork (exempt, like
  Ham art); control sizes (48/96/240dp etc.) are sizes, not spacing —
  kept deliberately. Legacy `EmptyState` superseded by `HamEmptyState`
  (3 call sites migrated; dead `TimetableScreen.kt` placeholder untouched).
- Legacy `theme/Color.kt` (fully unused v1 palette) deleted; fallback gray
  lives in tokens as `Neutral.Gray`.

## Final D0 → D7 comparison

| Screen | D0 lows | Final |
|---|---|---|
| Today | Hierarchy 3, Motion 2, Feel 3 | Hero + strip + gutter; 4s except D5-owned 3s |
| Tasks | Clutter 2, Motion 2 | Groups + swipe/undo; 4s except D5-owned 3s |
| Timetable | Feel 2, Interaction 2 | Pill + now-line + outlines; 4s except D5-owned 3s |
| More/Settings | Feel 3, Interaction 3 | Icons + Ham rows/inputs; Motion 3 → D5 |
| Pomodoro | Motion 2 | Ham ring + buttons; Motion 3 (breathing ring + celebration deferred to a polish pass) |
| Vocab (new) | — | Blossom-native list + session, round-1 4s (Motion 3; flip already 400ms, press/float from catalog apply) |

Open threads for the owner: Material Symbols artifact (needs network);
Tasks Clutter round 2 (hide filters when short); timetable gutter clip;
Task-2 V2 management (bulk/search/settings) in Blossom style.
