# HamDars — UI / DESIGN SYSTEM BASELINE (Phase 0)

> Nothing here was redesigned, restyled, or "fixed". This records what the UI
> system *is*, and where it contradicts itself.

---

## 1. Design direction

The active design language is **«حاشیه‌نویس»** ("margin notes") — the app as a
well-kept paper notebook: warm paper background, ink hierarchy, green study
marks, restrained terracotta reserved for urgency. Source of truth:
`docs/design/HamDars_Hashiynevis_DesignPackage/DESIGN_SPEC.md`.

`ui/theme/Theme.kt:16-28` records that this **supersedes** an earlier v3
"Blossom" palette, and that the two source documents disagreed on
`onSurfaceVariant`; the conflict was resolved **on measured evidence**
(DESIGN_SPEC's `#6F756F` measures 4.26:1 on `background`, below WCAG AA for body
text; BUILD_PROMPT's `#424741` measures 8.59:1). BUILD_PROMPT's values ship, and
`TokenContrastTest` locks the choice. **This is the strongest piece of design
discipline in the repository.**

Brand palettes are **pinned on purpose** — no dynamic colour
(`Theme.kt:150-153`) — so the paper canvas and margin-rule signature are
identical on every device and in every screenshot.

---

## 2. Colour

Two hand-written M3 `ColorScheme`s (`Theme.kt:29-101`), fully specified.

| Role | Light | Dark |
|---|---|---|
| `primary` (study green) | `#315A4A` | `#9ED2B8` |
| `primaryContainer` | `#D7E8DE` | `#315A4A` |
| `secondary` (terracotta — urgency only) | `#8D4A2F` | `#E3A78A` |
| `background` (paper) | `#F7F3EB` | `#171A18` |
| `surface` | `#FFFCF6` | `#202420` |
| `onSurfaceVariant` | `#424741` | `#D7D9D4` |
| `outline` | `#6F756F` | `#9A9B94` |
| `error` | `#A64032` | `#FFB4A8` |

Additional colour systems:
- **`HamUrgency`** (`Theme.kt:108-117`) — a 3-step deadline ramp
  (`Normal`/`Soon`/`Urgent`) with **separate hand-picked light and dark values**
  for each, plus a Persian word. Documented as *never colour alone*: every
  bucket ships with an icon and an explicit word, so state survives
  colour-blindness and greyscale.
- **`Status`** (`DesignTokens.kt:72-82`) — success/warning/error with AA on both
  themes; `ErrorLight` deliberately **mirrors the M3 `error` role** so a status
  badge and an error surface are never two different reds.
- **`Neutral.Gray`** (`DesignTokens.kt:85-87`) — theme-independent, used as the
  corrupt-colour fallback in `CoursePalette.parse` (`SharedWidgets.kt:67-72`).
- **`LocalHamDarkTheme`** (`Theme.kt:177`) — publishes whether the dark scheme is
  active, because several components must pick a *different* colour for the same
  concept per theme. The KDoc explains that deriving this from `background`
  luminance inside a component "looks clever and is wrong the first time a
  component is drawn on a coloured surface".

**Dark mode:** follows the system (`isSystemInDarkTheme()`), overridable in debug
builds only via `SET_THEME` / the `hamdars_debug_theme` pref
(`Theme.kt:119-140`). There is **no in-app light/dark setting for users**.

---

## 3. Typography

`ui/theme/Type.kt` + `TypeScale` (`DesignTokens.kt:38-46`).

| Token | Value |
|---|---|
| LABEL | 13 sp |
| BODY | 15 sp |
| TITLE | 18 sp |
| HEADLINE | 24 sp |
| DISPLAY | 30 sp |
| NUMERAL_HERO | 42 sp |
| LINE_HEIGHT | 1.6 |

`HamNumeralHero` also exists as a **`TextStyle`** at `Type.kt:92` and is used in
production at `TodayScreen.kt:924` and `ChellehDetailScreen.kt:245`. A
**differently-typed** `HamNumeralHero` **composable** exists at
`HamDeadline.kt:116` with **zero call sites** — a name collision (BUG-007).

Typography is tested: `ui/theme/TokenContrastTest.kt` (7) does real WCAG
luminance maths on the token pairs.

---

## 4. Spacing, radius, elevation

`DesignTokens.kt:17-67`, all tokenised.

- **`Spacing`** — exactly seven values: `S1` 4, `S2` 8, `S3` 12, `S4` 16,
  `S5` 24, `S6` 32, `S7` 48 dp. `S7` doubles as the 48 dp minimum touch target.
- **`Radius`** — delegates to `HamShapes`: `Input/Control` 14, `Card` 18,
  `Hero` 22, `Sheet` 28, `Chip` 999 (the only pill, deliberately).
- **`Elevation`** — 4 levels (0/1/4/8), in both `Float` and `Dp` form; dark
  theme uses tonal elevation, not shadows.
- **`StrokeWidth`** — `Hairline` 1 dp, `Thick` 3 dp.
- **Margin rule (the signature)** — `HamShapes.MarginRuleWidth` 4 dp,
  `MarginTickLength` 8 dp, `MarginTickWidth` 2 dp, drawn by
  `HamMarginRule` (`ui/kit/ham/HamMargin.kt:45`) and hosted by
  `ui/screens/today/TodayChrome.kt:76` `MarginRuleHost`, which is used on
  **6 surfaces** (Today, Timetable, Tasks, Weekly report, Vocab list, and
  inside `HamPage` for Pomodoro/Vocab review). It is `clearAndSetSemantics {}`
  so it is invisible to accessibility services, and out-of-range ticks are
  skipped rather than crashing.

---

## 5. Motion — **two competing token systems**

This is the most concrete design-system defect.

| | `ui/theme/Motion.kt` → `HamMotion` | `core/format/Motion.kt` → `Motion` |
|---|---|---|
| standard duration | **180 ms** | **240 ms** |
| emphasized duration | **300 ms** | **320 ms** |
| micro / fast | 120 ms | `MICRO_MS` 120 |
| settle | 350 ms | — |
| standard easing | `CubicBezier(0.2, 0, 0, 1)` | same, split into `EASING_X1..Y2` |
| emphasized easing | `CubicBezier(0.05, 0.7, 0.1, 1)` | — |
| exit easing | `CubicBezier(0.3, 0, 1, 1)` | — |
| tactile spring | damping **0.78**, stiffness **520** | damping **0.85**, stiffness **380** |
| soft / celebration | damping 0.9, stiffness 280 | `CELEBRATION_STIFFNESS` 260 |
| extras | `RingStroke` 9, `RingHeroStroke` 12, `RingSize` 92, `RingHeroSize` 224, `PressScale` 0.985 | `systemAnimatorScale()`, `scaled()` |

- `HamMotion` is used by **5 files**; `Motion` by **9 files**.
- **`ui/kit/ham/HamPress.kt` imports BOTH** and mixes them in a single expression
  (`dampingRatio = if (scale > 0f) HamMotion.TactileDamping else Motion.SPRING_DAMPING`) —
  the clearest possible proof that there is no single source of truth.
- **35 raw `tween(` / `spring(` literal call sites** bypass tokens entirely
  (excluding both token files).
- The `core/format/Motion` KDoc itself says the constants are the "v3 Blossom"
  values, i.e. **it was never updated** when the direction changed to
  «حاشیه‌نویس».

**What is genuinely good:** every token-carrying component respects the system
animator scale, so "remove animations" works — `hamPress` (`:41`, `:59-61`),
`HamSkeleton` (`:35-43`), `HamEmptyState` (`:60-76`), `HamHabitRing`. The
`HamMotion` KDoc states the reduced-motion contract correctly ("semantic
feedback is carried by colour and state, never by the movement alone").

**The one gap:** the bottom-nav icon bounce (`HamdarsNavApp.kt:199-213`) does
**not** consult `Motion.systemAnimatorScale()`, so it is the app's single
animation that ignores the accessibility setting.

---

## 6. Reusable components

### 6.1 `ui/kit/FormKit.kt` — form primitives (215 lines)

| Component | Signature highlights | Prod. uses |
|---|---|---|
| `FormSheet` | `title, onDismiss, onSave, saveLabel="ذخیره", saveEnabled, content: @Composable ColumnScope.()` | **4** |
| `SectionLabel` | `text, modifier` | 26 |
| `InlineError` | `msg, modifier` | 11 |
| `ChipSelectRow<T>` | `options: List<Pair<T,String>>, selected, onSelect` | 8 |
| `StepperField` | `label, value, onValueChange, range, step=1, unit` | 7 |
| `ValueField` | `label, valueText, onClick, isError, supportingText` | 1 |

`ValueField` carries a **load-bearing** comment (`:151-153`): it must be a
`Button`, not a `readOnly TextField`, recording a regression in the Chelleh
wizard start-date field. Good practice.

### 6.2 `ui/kit/ham/` — the `Ham*` design kit (16 components)

Production usage is tabulated in `SCREEN_INVENTORY.md` §C. Highlights:

- `HamPress` — the interaction primitive. `Modifier` extension, scale **0.985**
  (deliberately shallow: at the v3 0.97 a 224 dp hero visibly shrinks and the
  numeral appears to move, which is the wrong message for a confirm action),
  **no ripple** (a ripple on a paper-textured surface "reads as a smudge"),
  light haptic, `Role.Button`, gated on the animator scale.
- `HamEmptyState` — 4 `Canvas`-drawn artworks (`HamEmptyArt{Courses,Tasks,Vocab,
  Report}`), 4 s / 2.5 s bob gated on the animator scale, optional action.
- `HamDeadlineChip` + `DeadlineBucket` + `countdownBucket` — the urgency system;
  `countdownBucket` is pure and unit-tested in 9+4 tests.
- `HamProgressRing` — **explicitly mirrors its sweep for RTL**
  (`sweepAngle = if (rtl) -sweep else sweep`, `:50,63`) with the comment
  "`Canvas` does not inherit layout direction". This is the correct, hard-won
  fix for the class of bug the AGENTS.md RTL rule exists to prevent.
- `HamButton` — 4 variants (`Filled, Tonal, Text, Icon`) + a `loading` slot;
  **19 production uses**, the most-used kit component.
- `HamSheet` — 9 uses; `saveLabel = null` collapses it to a single action.

### 6.3 Screen chrome — `ui/screens/today/TodayChrome.kt` (408 lines, 13 composables)

The de-facto page furniture, shared across 6+ screens:
`MarginRuleHost`, `TodayTopBar` (3), `RouteTopBar` (5), `RouteBackButton` (2),
`HamPage` (2), `SectionHead` (8), `PaperHeroCard` (1), `PaperRow` (8),
`IconTile` (6), `PaperChip` (3), `hamHeaderText` (3), `Eyebrow` (1), `hairline` (3).

---

## 7. Dialogs & sheets — **four competing mechanisms**

| Mechanism | Where | Notes |
|---|---|---|
| `ModalBottomSheet` via `FormSheet` | `ui/kit/FormKit.kt:46` | 4 uses |
| `ModalBottomSheet` via `HamSheet` | `ui/kit/ham/HamSheet.kt:32` | 9 uses; `Radius.Sheet` top corners, scrolls its own content |
| **bare `ModalBottomSheet`** | `ui/onboarding/WhatsNewSheet.kt:26` | does not use either wrapper |
| `AlertDialog` | `ConfirmDialog`, `ConsentDialog`, `ModeSheet`-alikes, 5 private dialogs | ~12 uses |

`HamSheet`'s KDoc (`:28`) states *"D4 migrates FormSheet call sites here screen
by screen"* — the migration is **acknowledged and unfinished**, with 4 live
`FormSheet` sites remaining. Combined with the screen-local
`ChunkActionsSheet` / `TimeFieldDialog` / `DurationFieldDialog` /
`VocabDeckPickerSheet` / `CreateDeckSheet` / 4 VocabDeck sheets, the sheet
vocabulary is effectively unstructured.

---

## 8. Dead / unused UI surface (BUG-007)

| Component | File:line | Production uses |
|---|---|---|
| `HamNavBar` + `HamNavItem` | `ui/kit/ham/HamNavBar.kt:34,:14` | **0** — raw `NavigationBar` used instead, colours duplicated |
| `HamTimelineRow` | `ui/kit/ham/HamMargin.kt:92` | **0** |
| `HamTileMark` | `ui/kit/ham/HamMargin.kt:126` | **0** — docstring claims a use that does not exist |
| `HamNumeralHero` (composable) | `ui/kit/ham/HamDeadline.kt:116` | **0** — name shadowed by a `TextStyle` |
| `SmallCard` | `ui/screens/today/TodayChrome.kt:393` | **0** |
| `TimelineBar` | `ui/screens/EmptyState.kt:60` | **0** |
| `ProxySection` | `ui/screens/ai/AiSettingsSections.kt:55` | **0** — superseded by `ProxySubScreen` |
| `AiActionConfirmation` (2 overloads) | `ui/screens/ai/AiActionConfirmation.kt:80,:186` | **0** — only the debug preview + a unit test |
| whole file | `ui/screens/TimetableScreen.kt` (24 lines) | **0** — superseded 24-line stub (BUG-006) |

That is **9 exported design-system symbols with zero production call sites** —
roughly a third of the kit's surface area. The kit's own debugging story
(`HamGallery`) is the only place several of them are rendered, so the gallery
and production have already drifted.

---

## 9. Duplicated UI logic

| Duplicate | Locations | Divergent? |
|---|---|---|
| `taskTypeLabel` | `ui/screens/tasks/TaskDetailDialog.kt:126` and `ui/screens/JalaliDatePickerDialog.kt:31` | Both compiled; **same intent, two implementations** |
| `priorityLabel` | `TaskDetailDialog.kt:135` and `JalaliDatePickerDialog.kt:41` | **YES — divergent fallback branches**: `else -> "کم"` vs `else -> p` |
| `hamHeaderText` | `ui/screens/today/TodayChrome.kt:94` (3 uses) **and a private re-implementation inside `TodayScreen.kt:466`** | **YES** |
| bottom-nav colours | `HamdarsNavApp.kt:219-225` vs `HamNavBar.kt` | duplicated by copy-paste, kept in sync "by hand" per the comment |
| motion tokens | see §5 | **YES, different values** |
| weekly report | `core/report/WeeklyReport.kt` and `webremote/WebApi.kt:595-628` | **two implementations of the same report** |

---

## 10. Accessibility, RTL and localisation

### RTL — handled deliberately and mostly correctly
- **Forced app-wide**: `LocalLayoutDirection provides LayoutDirection.Rtl`
  (`Theme.kt:155`). Verified on device: the device locale is **`en-US` (LTR)**
  and the app still renders RTL. This is the correct decision for a
  Persian-only app and it works.
- `AutoMirrored` icons are used where direction matters (`MoreScreen.kt:12`,
  `MoreScreen.kt:86`, `HabitsScreen.kt:146`, `CourseDetailScreen.kt` back arrow).
- Nav transitions flip sign for RTL (`HamdarsNavApp.kt:147-153`).
- `Canvas` does **not** inherit layout direction, so `HamProgressRing` mirrors
  its sweep by hand. This is the documented trap behind the AGENTS.md RTL rule.
- **Known exposure:** there is **no automated RTL test of any kind.** The
  2026‑09‑27 incident (an `Alignment.CenterEnd` landing on the physical *left*
  under forced RTL) passed visual inspection and was caught only by comparing
  the render against its mockup. `tooling/fontscale_sweep.py` is the only
  automated measurement tool and it deliberately reports **candidates, not
  verdicts**, because `uiautomator` reports *clipped* bounds.

### Accessibility
- Touch targets: the kit enforces 48 dp minimum on interactive controls
  (`HamChip` via `defaultMinSize(Spacing.S7)`, `HamHabitRing` `:49`,
  `HamTaskCheck` `:58`, `MoreItem` via `defaultMinSize(Spacing.S7)` with a
  comment recording that the fontScale-130 % sweep measured that row at 41.9 dp).
- `Role.Button` / `Role.Checkbox` are set on `hamPress`, `HamHabitRing`,
  `HamTaskCheck`.
- `contentDescription` is set on icons and on `HamDeadlineChip`
  (`HamDeadline.kt:89-92`, semantics `contentDescription` = the Persian word).
- The margin rule is `clearAndSetSemantics {}` — decorative, correctly hidden.
- The urgency system **never relies on colour alone** — icon + Persian word.
- **Gaps:** no accessibility test, no `Accessibility Scanner` run, no
  automated focus-order or `contentDescription`-coverage audit, no
  `Modifier.semantics { }` consolidation, and no `LiveRegion` for async results.
  TalkBack behaviour is **UNKNOWN**.

### Font scale
`tooling/fontscale_sweep.py` walks the tab roots at `fontScale` 130 % and
reports interactive controls under 48 dp with a screenshot each. It is
**manual-only** and reports candidates, not verdicts. Device `font_scale`
observed at 1.0, so no sweep was run in this phase.

### Visual QA process (as documented, not as performed here)
Design mockups → device screenshot → visual comparison. `tooling/render_mockups.py`
renders the reference PNGs into `docs/design/reference/`; the per-screen
implementation loop compares against them. AGENTS.md requires the render to be
captured **next to** its reference mockup and requires each screen's commit to
**name the RTL-prone elements it checked**. This is a genuinely strong process
constraint — but it is entirely human-executed, with no screenshot-diff
automation (Paparazzi and Roborazzi are both absent).

---

## 11. What is genuinely strong

1. **Tokenised spacing/radius/type/elevation** with a real contrast test
   (`TokenContrastTest`).
2. **A documented, evidence-resolved colour conflict** (WCAG measurements, not
   taste) — and the decision is locked by a test.
3. **Semantic urgency that survives greyscale and colour-blindness.**
4. **System animator-scale respected** by essentially every animated component.
5. **Forced RTL with `Canvas` mirroring handled explicitly.**
6. **48 dp targets enforced in the kit**, with a measurement tool and a recorded
   reason for the value.
7. **A component gallery** giving a concrete spec-by-example surface.
8. **`Canvas`-drawn artwork** — zero image assets, so zero image-loading cost
   and zero image-library dependency.
9. **A custom string audit** that bans Arabic-letter leakage and
   transliterated jargon and *asserts canonical terms are still present*, so a
   rename cannot silently delete a concept from the UI. `total: 0`, exit 0.

## 12. The inconsistencies, consolidated

| # | Inconsistency | Consequence |
|---|---|---|
| 1 | Two motion token systems with **different values**, mixed in one expression (`HamPress.kt`), + 35 animation literals | motion cannot be changed globally, audited, or reliably compared against the mockup |
| 2 | Bottom-nav icon bounce ignores the animator scale | the only animation that breaks the reduced-motion contract |
| 3 | Four sheet/dialog mechanisms; an acknowledged, unfinished migration | inconsistent sheet chrome, padding, dismissal behaviour |
| 4 | `HamNavBar` unused, colours duplicated by copy-paste | the kit and the app can drift with no signal |
| 5 | 9 exported components with zero production uses | ~1/3 of the kit is unverified in production; gallery ≠ production |
| 6 | `priorityLabel` duplicated with **divergent fallback branches** | the same task can render a different priority label depending on which screen asked |
| 7 | `hamHeaderText` re-implemented privately in `TodayScreen` | header formatting can diverge between screens |
| 8 | Weekly report implemented twice (core + WebRemote) | two sources of truth for the same numbers |
| 9 | **Zero Compose UI tests, zero screenshot tests, zero Espresso** despite `ui-test-junit4` and `espresso-core` being declared | no layout, RTL, empty-state, dark-mode or a11y regression can be caught automatically |
| 10 | **Zero Android Lint** (unrunnable offline) | no unused-resource, accessibility, or correctness lint signal at all |
| 11 | Forms hold 7–13 fields in `remember`, not `SavedStateHandle` | rotation, font-scale change, or process death silently discards user input |
| 12 | Only 5/24 destinations have a loading state; 12/24 an empty state; 4/24 have none of empty/loading/error | inconsistent perceived reliability; several screens can appear simply broken |
| 13 | The bottom bar is visible on all 24 destinations with no per-route control, so each secondary screen adds its own back button | two back affordances; inconsistent chrome |
