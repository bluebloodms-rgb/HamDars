# DESIGN_SYSTEM.md — "Blossom" v3 (Task 3 of 5)

> Single source of truth for the HamDars visual language. Token values live
> in `ui/theme/` + `core/format/Motion.kt`; this file explains usage.
> Evidence: `test-evidence/design/` (baseline, d2–d6, components).
> Critiques: `DESIGN_AUDIT.md` (D8 per screen). Spec: `DESIGN_SPEC.md`.

## Tokens

| Group | Values | File |
|---|---|---|
| Spacing | 4 / 8 / 12 / 16 / 24 / 32 / 48 (`S1..S7`) — nothing else | `DesignTokens.kt` |
| Radius | input 14, card 20, sheet 28, chip full | `DesignTokens.kt` |
| Elevation | 0 / 1 / 4 / 8 (+ Dp mirror `ElevationDp`) | `DesignTokens.kt` |
| Strokes | hairline 1dp, thick 3dp | `DesignTokens.kt` |
| Type (Vazirmatn) | display 34/700 (heroes + big numbers), headline 26/700, title 18/600, body 16/400 ×1.6, label 13/500 | `Type.kt` |
| Motion | micro 120 / standard 240 / emphasized 320, easing (0.2,0,0,1); interaction spring 0.85/380; celebration spring 260 + overshoot | `Motion.kt` |
| Status | success green, warning amber, error red; neutral gray (fallback only) | `DesignTokens.kt` |

Colors — light: bg `#FAF8F5`, surface `#FFFFFF`, variant `#F1EDE6`,
outline `#DDD6C8`, primary `#2D6A4F` (+container `#B7E4C7`), secondary
amber `#A47148` (+container `#F0E3D5`), tertiary terracotta `#A44A3F`
(+container `#F5DDD8`, **urgency/deadlines only**). Dark: bg `#14161A`,
surface `#1B1E23`, variant `#23262C`, outline `#3A3E45`, primary `#7FC79E`
(+container `#1F4735`), secondary `#D4A373` (+container `#4A3524`),
tertiary `#E08A7E` (+container `#5C2822`). Full role table + AA proofs:
`TokenContrastTest` (all body pairs ≥4.5; light `onSecondary` ≥3.0,
large/bold-only by design).

Rules: roles, never hex, outside `Theme.kt`; new values enter token files
first; dark uses tonal elevation, not shadows; no dynamic color; RTL
forced app-wide.

## Components (`ui/kit/ham/`, gallery: debug `design-gallery` route)

| Component | Usage |
|---|---|
| `HamButton` filled/tonal/text/icon | Primary action per screen max 1; icon = 48dp, Persian contentDescription on the Icon |
| `HamCard` | Radius-20 surface cards; press spring built in |
| `HamChip` | 48dp min-height filters; selected = primaryContainer |
| `HamInput` | Label + helper + inline Persian error (never modal) |
| `HamSheet` | Radius-28 top, sticky ذخیره/انصراف; all multi-field forms migrate here |
| `HamListRow` | 48dp+ rows with divider + ‹ chevron; hub rows |
| `HamEmptyState` | 4 geometric arts (courses/tasks/vocab/report, ≤12 paths); 4s/8dp float |
| `HamSkeleton` | Loading placeholders; static when animations are off |
| `HamProgressRing` | Habit rings, session progress, pomodoro dial; Persian labels |
| `HamNavBar` | Previewed; shell migrates with tab motion (D5 done) |
| `HamTaskCheck` / `HamHabitRing` | Task spring-check + 250ms strike; habit 300ms ring fill; both haptic |
| `hamPress` | 0.97 + spring return + light haptic on any clickable surface |

## Motion catalog (all 120–320ms, remove-animations respected)

Task check (spring + 250ms strike + haptic) · habit ring (300ms + haptic) ·
card press (0.97 + spring return) · sheet (slide+fade+scrim 280ms-class) ·
tab switch (shared-axis horizontal 200ms, RTL-mirrored + icon bounce) ·
vocab flip (rotateY 400ms emphasized) · deadline ramp (green→amber→
terracotta) · empty float (4s/8dp) · swipe-to-done (primaryContainer + undo
snackbar; terracotta reserved for deletes) · snackbars over non-essential
dialogs (destructive confirmations stay dialogs). Measured release:
287 frames over 10 tab switches, 4.18% janky, p50 8ms / p90 19ms —
same class as the instant baseline, transitions kept.

## Accessibility

48dp targets on all Ham interactives (M3 FilterChip/Button platform
standards documented as-is); Persian contentDescriptions on icon-only
buttons (decorative icons beside text labels stay null); full RTL +
Persian digits + Jalali; every user screen verified at 130% font.

## Before / after

`test-evidence/design/baseline/` → `d2_` (tokens) → `d4_*` (screens) →
`d6_*` (flows). Component states: `components_gallery_*`.
