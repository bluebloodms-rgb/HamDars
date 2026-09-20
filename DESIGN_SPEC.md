# DESIGN_SPEC.md — "Blossom" Redesign (Task 3 of 5)

> Human gate: approved by the owner (D1). Direction: "Calm Notebook".
> Sequencing: Task 2 vocab UI (V2–V4) is built directly in the Blossom
> language after D2 — no old-style screens, no re-do; D4 covers vocab
> as a first-class citizen.

## D0 — Research notes (half-page each)

**1. Material 3 / Expressive (m3.material.io).** Tonal color system: one seed
generates 5 tonal palettes; dark theme uses tonal elevation overlays instead
of shadows. Shape morph: 7-shape scale (extra-small→full) carries meaning —
our mapping is input 14 / card 20 / sheet 28 / chip full. Type scale is
role-based (display/headline/title/body/label), not size-based; Persian needs
its own line-height (×1.6) since Latin descender metrics don't fit Vazirmatn.
Kept: seed-generated palettes; replaced the slate-purple secondary/tertiary
with warm amber/terracotta roles, each with a locked container pair.

**2. M3 motion (m3.material.io/styles/motion).** Tokens over raw milliseconds:
~100ms micro, ~200–300ms standard/emphasized; standard easing
`cubic-bezier(0.2, 0, 0, 1)` (fast-out, gentle stop — calm); emphasized easing
only for large transitions (sheet, flip). Springs only for finger-tracking or
delight (press return, celebrations). Anything that can't hold 60fps is cut.

**3. Compose M3 design systems (developer.android.com).** Theme layering:
`ColorScheme + Typography + Shapes` provided once at the root; components read
roles, never hex. Custom roles (status ramp, course colors) live beside — not
inside — `ColorScheme`, via token objects like current `Status`/`Brand`.
Migration: extend `DesignTokens.kt` in place (v2→v3), keep object names stable
where only values shift.

**4. Now in Android (theme/typography only).** One `Type.kt` owning the full
scale, weights mapped to the bundled family, `lineHeight` per role; dark/light
schemes as explicit value objects (no runtime derivation). Matches our
`Theme.kt` shape — we keep the file layout, change values + add v3 roles.

**5. Material Symbols (fonts.google.com/icons).** Single rounded variable icon
family replacing mixed `material-icons-extended` usage, consistent optical
size; `AutoMirrored` variants for directional icons only. Offline-safe: font
glyphs in the existing dependency, no downloads.

**6. Predictive back (touch-and-input/predictive-back-gesture).** Opt-in via
manifest/activity flag; M3 sheets and NavHost get system-driven animations.
Our sheets (`FormSheet`→`HamSheet`) and the full-screen review session adopt
it; no custom back handling that fights the system animation.

## D0 — Baseline

Fresh captures in `test-evidence/design/baseline/` (Today, Tasks, Timetable,
Pomodoro, More, one form sheet, one empty state, light). Scores + critique in
`DESIGN_AUDIT.md` (D8 rubric, 0–5 per axis, evidence-linked).

## D1 — Direction: "Calm Notebook" (v2 evolution, not revolution)

Warm paper background, generous whitespace, large friendly Vazirmatn type,
deep green `#2D6A4F` as the single brand signature, gentle springy motion.
The tidy notebook of a student with good taste — never an admin dashboard.
Changes vs v2: warmer surfaces (paper `#FAF8F5`), amber secondary replacing
slate-purple, terracotta strictly for urgency/deadlines, larger radii
(cards 16→20, inputs 12→14), display/headline up a step, one icon family,
motion quickened (150→120 micro) with the M3 standard easing, springs for
press/celebration only.

## v3 tokens (D2 codes exactly these — no invention)

- **Light:** bg `#FAF8F5`, surface `#FFFFFF`, surfaceVariant `#F1EDE6`,
  outline `#DDD6C8`; onBackground `#1C1B17`, onSurface `#23211C`,
  onSurfaceVariant `#6B6557`; primary `#2D6A4F`, primaryContainer `#B7E4C7`,
  onPrimaryContainer `#0B2E1F`; secondary `#A47148` / container `#F0E3D5`;
  tertiary `#A44A3F` / container `#F5DDD8` (urgency/deadlines only).
- **Dark:** bg `#14161A`, surface `#1B1E23`, surfaceVariant `#23262C`,
  outline `#3A3E45`; primary `#7FC79E`, primaryContainer `#1F4735`,
  onPrimaryContainer `#D7F0E0`; secondary `#D4A373` / container `#4A3524`;
  tertiary `#E08A7E` / container `#5C2822`.
- **Type (Vazirmatn):** display 34/700 (heroes + big numbers only), headline
  26/700, title 18/600, body 16/400 ×1.6, label 13/500; tnum for times/list
  numbers where supported.
- **Spacing:** 4/8/12/16/24/32/48 (unchanged). **Radius:** input 14, card 20,
  sheet 28, chip full. **Elevation:** 3 levels, soft ambient shadows; dark
  uses tonal elevation.
- **Motion (`Motion.kt`):** micro 120 / standard 240 / emphasized 320, easing
  `(0.2, 0, 0, 1)`; interaction spring `dampingRatio 0.85, stiffness 380`;
  celebration spring stiffness 260 + mild overshoot, celebrations only.
  Existing `Motion.scaled()` (remove-animations respected) wraps every duration.

## Micro-interaction catalog (exactly these, no more)

Task check (icon scale 0→1 spring + strike-through 250ms + light haptic);
habit check (ring fill 300ms + light haptic); card press (0.97 + radius −4dp,
springy return); sheet (slide+fade+scrim 280ms); tab switch (shared-axis
horizontal 200ms, RTL-mirrored + icon bounce); vocab flip (rotateY 400ms
emphasized); deadline ramp (green→amber→terracotta); empty-state float
(4s loop, 8dp bob); swipe-delete (terracotta + icon + undo snackbar);
snackbars over non-essential dialogs.

## Empty-state art

Geometric vectors only (brand palette, ≤12 paths): empty courses, tasks,
vocab decks, reports. No images, no emoji.

## Today screen — mockup description (D1 proof of direction)

Greeting row (short greeting + Jalali date) with a tappable 7-day week strip
(Saturday-first, today pill in primaryContainer). One hero "Next" card
(radius 20, course color edge, big `display` start time, title + countdown
chip). Timeline with a hairline minute gutter. Deadlines section with ramp
chips. Habits as a single calm row of rings. Vocab card only when queued.
One FAB. First-glance count ≤ 7 elements.

## Execution rules (locked)

ui/ + theme/tokens only (core/data/service/scheduler untouched; tangled files
separated first with zero behavior change); no literal visuals; RTL/Persian/
Jalali/digits/Vazirmatn always; every screen also at fontScale 130%; no blur
on animated elements; one screen per commit (build + full suite + install +
before/after shots); D8 self-critique loop per screen (all ≥4, max 3 rounds,
misses in `DESIGN_AUDIT.md`); D7 token-contrast unit test, 48dp targets,
Persian contentDescriptions, `DESIGN_SYSTEM.md`, before/after gallery.

## D8 rubric (per screen, written, with evidence)

Hierarchy / Rhythm / Readability / Consistency / Interaction / Motion /
Clutter / Feel — 0–5 each; 5 = target named in the task, 2 = failure mode.
Record D0 baseline and final comparison in `DESIGN_AUDIT.md`.

## v2 (explicitly out of scope)

Audio/images/cloze vocab, shared decks, AnkiWeb sync, .apkg import, reverse
cards, FSRS implementation, ±5% seeded fuzz (all recorded here, not built).
