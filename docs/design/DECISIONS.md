# Design decisions — «حاشیه‌نویس»

Deviations from `HamDars_Hashiynevis_Design_Package/mockups/*.html` that are
**deliberate**. A future session reading only the mockups will see these as
mistakes and "helpfully" revert them. Each line says why, so the reasoning
survives even when the code does not look obviously right.

The mockups are a *visual* reference, not a feature list. Where the app has
functionality the mockup does not draw (planner buttons, week strip, chelleh
habits, deck picker, the Persian FAB label), that functionality stays — only
its visual treatment follows the mockup.

---

## 1. The planner buttons are quiet outlines, not a filled primary pair

**Mockup:** draws no planner control at all.
**Shipped:** two `OutlinedButton`s side by side ("برنامه امروز" / "برنامه هفتگی").

Two full-width buttons directly beneath the hero made a *utility* the loudest
element on the page and buried the one thing the design says should be looked
at. The hero owns the emphasis; the planner is a shortcut, not a call to
action. Same actions, same `TodayViewModel` calls.

## 2. The active bottom-nav pill is `primaryContainer`, not `secondaryContainer`

**Mockup:** `.nav a.active { background: var(--pc); color: var(--onpc) }` —
pale green.
**Shipped:** matches the mockup.

M3's default `NavigationBarItem` indicator is `secondaryContainer`, which under
this palette is **terracotta** — the colour DESIGN_SPEC §1 reserves for
restrained urgency warnings. A permanently terracotta tab pill made "where am I"
competing with "this is late", which spends the urgency channel on navigation.
Confirmed by the owner 2026-09-27.

## 3. The FAB keeps its Persian label

**Mockup:** icon-only 56dp FAB.
**Shipped:** `ExtendedFloatingActionButton` reading "تسک جدید", in `primary`
with the 18dp radius.

The mockup can afford an icon-only affordance; a study app opened by someone
mid-task should not. The colour and radius follow the mockup, so the visual
weight matches without the discoverability regression.

## 4. Timeline nodes are ringed in the course colour, not the primary

**Mockup:** every node is `--p`.
**Shipped:** the course's own colour, and the urgency ramp when at-risk.

The course colour is real data the app already has and the mockup has no
concept of. Differentiating sessions at a glance is worth more than the
mockup's uniformity; at-risk still moves to the urgency ramp so an overdue
block can never be mistaken for a normal one.

## 5. The empty-state SVGs are Canvas, not XML vector drawables

**Mockup/package:** four `empty-*.svg` files.
**Shipped:** faithful Canvas ports in `HamEmptyState`.

They colour strokes with `currentColor` and the accent custom properties
`--p/--s/--t`. Compose publishes no XML theme attributes, so an XML port would
have had to freeze the colours and go dark-blind. `currentColor` maps to
`outline`. Geometry is ported 1:1 from the 180x150 grid.

## 6. The icon set is unchanged

**Mockup:** Material Symbols Rounded.
**Shipped:** `material-icons-extended`.

Swapping the icon set is a dependency and accessibility change, not a styling
one, and belongs in its own change with its own review.

## 7. The shared `HamNavBar` is not the shell's nav

`HamdarsNavApp` keeps raw M3 `NavigationBar` because it carries the D5
icon-bounce that `HamNavBar` has no slot for. The colours are duplicated in
both places and commented so they cannot drift. Reconciling them is worth a
ticket; until then, change both.

---

## Reversing any of these

Don't, without asking. Each one is a considered trade recorded because the
mockup alone does not explain it. If a design decision needs to change, change
it here first, with the reasoning, so the next session inherits a record
instead of a puzzle.

## 8. The nav label is allowed to wrap at fontScale 130%

**Observed:** at 130% "برنامه هفتگی" wraps to two lines inside the 80dp bar.
**Shipped:** left as is.

It stays legible and is not clipped. The alternatives were both worse: shrinking
the nav label to prevent the wrap costs legibility at 100%, which is the size
almost every user runs at, and forcing a single line would ellipsise a Persian
label — and a truncated Persian word is unreadable in a way a truncated English
one is not. Accepted by the owner 2026-09-27.
