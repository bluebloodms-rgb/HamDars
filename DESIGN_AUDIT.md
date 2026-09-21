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

VM: greeting (day-part Persian), hero (next class by start time else nearest
deadline, with tab target), Saturday-first week strip (single-letter days,
today pill), vocab queues flow (empty until V2). UI: HamCard hero with
display-size time + course dot + ramp chip, tappable week strip (opens
timetable = week context), minute gutter + color bar on timeline rows,
tertiary/secondaryContainer deadline ramp, at-risk + growth-success colors
fixed to roles, vocab card + deck picker (navigates to V2's
vocab/review/{id}; unreachable until V2 builds it — no creation UI exists).
Nav: Today route gains onOpenTimetable/onOpenTasks (same popUpTo pattern as
the bottom bar). 227/227 green, audit 0, assembleDebug green, installed OK.
Round-1 screenshots (light/dark populated + empty + 130%) PENDING — phone
dropped mid-capture twice tonight; seeded JSON ready at
/tmp/opencode/today_seed.json (recreate on the day: course + session 22:00
+ overdue/today tasks + habit via DEBUG_RESTORE).
