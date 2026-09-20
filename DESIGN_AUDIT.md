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
