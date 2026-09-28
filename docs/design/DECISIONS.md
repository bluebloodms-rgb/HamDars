# Design decisions — «حاشیه‌نویس»

Deviations from `docs/design/HamDars_Hashiynevis_Design_Package/mockups/*.html` that are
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

---

## 9. A confirmation leads with its primary action, on the right

**Mockup:** `18-chat.html` → `.action-actions { display:grid; grid-template-columns:1fr 1fr 1fr }`
with «انجام بده» · «ویرایش» · «بی‌خیال» in that DOM order.
**Shipped:** the same order — confirm rightmost, dismiss leftmost — in **both**
the chat action card and the A3 confirmation dialog.

In a forced-RTL grid the first cell is the rightmost, so the mockup puts the
primary action **first** in reading order. That reverses REBUILD §4.6's older
"primary action LAST in RTL rows", and the reversal is deliberate:

- **§4.6's rule is about a row you scan** — bottom nav, a list of links, a
  settings list — where the primary sits at the end of the sweep.
- **A confirmation is not that.** It is a small control group the user reaches
  for with a specific intent already formed ("I said yes, do it"). Leading with
  the affirmative matches the platform's own dialogs, and it is what the owner
  drew for this exact surface on 2026-09-27.

REBUILD §4.6 was amended to state both rules rather than one. **Two confirmation
surfaces in one feature must not disagree about which side the primary is on** —
the dialog was changed to match the card, not the other way round, because the
card is the newer and more specific reference.

## 10. The chat's static note is the mockup's short line, not its long sentence

**Mockup:** the *long* sentence
(`گفتگو با همیار در حالت محلی فعال نیست؛ …`) is an **AI bubble**; the
`.local-note` at the bottom is the one-line `چت فقط در حالت اتصال به سرور در دسترسه.`
plus a link.
**Shipped:** matches. The long sentence is only ever what the assistant *says*
(`ChatFormat.reasonText`); the static note is the short form
(`ChatFormat.localNoteText`), with one exception: `NOT_CONFIGURED` earns a
specific instruction, because there the fix is a settings field rather than a mode
switch.

Shipping the long sentence in the note wrapped it to two lines and stranded the
`wifi_off` icon vertically centred between them, where it read as belonging to
neither. That is the mockup-comparison failure mode exactly: a screen that looks
plausible and is not the designed one.

The note is also set at `labelMedium` rather than `bodySmall`/`labelLarge` —
the mockup's 11.5px note with a 12px link fits one line, and a 12sp note with a
13sp link does not. The link is what costs the width.

## 11. The chat keeps the app's type tokens where the mockup diverges

**Mockup:** bubble text 13px; app `bodyMedium` is 14sp.
**Shipped:** `bodyMedium`, with `lineHeight = 25.sp` (the mockup's 1.8).

DESIGN_SPEC §3 fixes the scale at 14/23 and sets 1.6 as the line-height *floor*,
so the line-height is followed exactly (25/14 ≈ 1.8) while the size stays on the
shared token. A chat-only 13px type step would be a second scale for one screen,
and 1px buys nothing next to a 1.6→1.8 line-height difference that the eye
actually reads in Persian.

## 12. Lottie celebration animations: deferred, not adopted

**Owner decision, 2026-09-27: NO for now. Zero-dependency stands.**

`MICRO-INTERACTIONS.md` §"Celebration Lottie guidance (optional)" suggests
lightweight monochrome animations from lottiefiles.com, with a licensing caveat.
It is genuinely optional, and nothing in the package depends on it.

**Why this is recorded rather than just declined.** The file is still a live
reference, and the section is still there reading like a recommendation. Without
a recorded decision it gets re-litigated every session by someone who has not read
this — the "optional" label makes it look cheaper than it is.

**What Lottie would actually cost**, which is why "optional" is misleading:

- a new dependency (the app is at **zero** new dependencies by policy);
- **cache population** — an animation library needs a local asset cache, and on
  this device class that is a real storage and lifecycle surface, not a
  one-line `remember` of an asset;
- **R8 surface** — keep-rules for the parser, verified against the release build
  with the APK-alignment discipline used for B17;
- **licensing** — per-asset, per-use, re-checked on every swap, because an
  animation pulled from a community site is the exact thing that quietly
  becomes a legal problem later.

The Canvas celebrations (`HamChellehRing`, `HamHabitRing`) already ship and work.

**If a future owner review finds them cold**, Lottie re-enters as a
**properly-scoped dependency decision** covering all four bullets above, with the
scope written down *before* any code — not as a drive-by that picks a library and
discovers the cache problem afterwards.

## 13. The modal confirmation inherits the chat action card's grid

**Audit GAP-3, owner decision 2026-09-27: build the modal confirmation against the
component gallery plus the existing A3 dialog semantics, on the chat grid.**

There is no mockup for a *modal* confirmation anywhere in the package — `grep` for
`dialog` across all 19 mockups returns nothing — because DESIGN_SPEC §10 says
confirmation is "an in-chat `Card`, never a dialog/modal". That is correct for chat,
but the app also has a real modal confirmation (`AiActionConfirmation`, used by
quick-add and the agent executors), and the package is silent about it.

So the modal **inherits** the chat action card's three-column action row
(«انجام بده» · «ویرایش» · «بی‌خیال», primary first in DOM = rightmost in RTL,
per §9 above) and takes its surface, type and spacing from
`17-component-gallery.html`. Recorded because an inheritance that was *decided*
is fine, and an inheritance that was *assumed* gets re-litigated.
