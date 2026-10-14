# HamDars — Design System Tokens & Component State Specs

## 1. Color Tokens

### 1.1 Core Palette (from DESIGN_SPEC.md §2 — unchanged)

#### Light Theme
| Role | Hex | On |
|------|-----|----|
| primary | #315A4A | #FFFFFF |
| primaryContainer | #D7E8DE | #153428 |
| secondary | #8D4A2F | #FFFFFF |
| secondaryContainer | #F3D9CB | #462112 |
| tertiary | #6C657A | #FFFFFF |
| tertiaryContainer | #E4DFEA | #383244 |
| background | #F7F3EB | #1D211F |
| surface | #FFFCF6 | #1D211F |
| surfaceDim | #DDD9D1 | #1D211F |
| surfaceBright | #FFFCF6 | #1D211F |
| surfaceContainerLowest | #FFFFFF | #1D211F |
| surfaceContainerLow | #F2EEE6 | #1D211F |
| surfaceContainer | #ECE8E0 | #1D211F |
| surfaceContainerHigh | #E7E3DB | #1D211F |
| surfaceContainerHighest | #E1DDD5 | #1D211F |
| onSurfaceVariant | #6F756F | — |
| outline | #6F756F | — |
| outlineVariant | #BFC2BA | — |
| error | #A64032 | #FFFFFF |
| errorContainer | #F8DAD4 | #45130D |
| inverseSurface | #2E322F | #F8F7F2 |
| inversePrimary | #A9DCC3 | — |

#### Dark Theme
| Role | Hex | On |
|------|-----|----|
| primary | #9ED2B8 | #17362A |
| primaryContainer | #315A4A | #E0F2E8 |
| secondary | #E3A78A | #472315 |
| secondaryContainer | #6E3A26 | #FCE3D7 |
| tertiary | #C9C0D5 | #342E3D |
| tertiaryContainer | #51495C | #EFE7F7 |
| background | #171A18 | #EDEBE5 |
| surface | #202420 | #EDEBE5 |
| surfaceDim | #121512 | #EDEBE5 |
| surfaceBright | #2A2E2B | #EDEBE5 |
| surfaceContainerLowest | #0F120F | #EDEBE5 |
| surfaceContainerLow | #1A1E1B | #EDEBE5 |
| surfaceContainer | #202420 | #EDEBE5 |
| surfaceContainerHigh | #2A2E2B | #EDEBE5 |
| surfaceContainerHighest | #343834 | #EDEBE5 |
| onSurfaceVariant | #C1C0BA | — |
| outline | #9A9B94 | — |
| outlineVariant | #474A45 | — |
| error | #FFB4A8 | #561F18 |
| errorContainer | #7F3026 | #FFDAD4 |
| inverseSurface | #EDEBE5 | #2E322F |
| inversePrimary | #315A4A | — |

### 1.2 Domain Accent Extensions (additive only — new role names)

| Domain | Role | Light | Dark |
|--------|------|-------|------|
| Study | studyPrimary | #315A4A | #9ED2B8 |
| Study | studyPrimaryContainer | #D7E8DE | #315A4A |
| Personal | personalTertiary | #6C657A | #C9C0D5 |
| Personal | personalTertiaryContainer | #E4DFEA | #51495C |
| Work | workPrimary | #3A4F6A | #7BA8D4 |
| Work | workPrimaryContainer | #E8EDF2 | #2C3E50 |
| Work | onWorkPrimaryContainer | #1A1A2E | #E3F2FD |

**WCAG AA/AAA contrast tables** — see `DOMAIN_ACCENTS.md`

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §2, `docs/04-visual/DOMAIN_ACCENTS.md`

## 2. Type Scale (identical to DESIGN_SPEC.md §3)

| Token | Size (sp) | Line Height (sp) | Weight |
|-------|-----------|------------------|--------|
| displayLarge | 30 | 38 | 700 |
| headlineLarge | 24 | 32 | 700 |
| headlineMedium | 22 | 30 | 700 |
| titleLarge | 18 | 28 | 700 |
| titleMedium | 15 | 24 | 600 |
| bodyLarge | 15 | 25 | 400 |
| bodyMedium | 14 | 23 | 400 |
| bodySmall | 12 | 20 | 400 |
| labelLarge | 13 | 20 | 600 |
| labelMedium | 12 | 19 | 600 |
| labelSmall | 11 | 18 | 600 |
| numeralHero | 42 | 44 | 700 |

Vazirmatn only. No faux bold. Flashcard words may remain Latin text but font is Vazirmatn.

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §3

## 3. Spacing (identical to DESIGN_SPEC.md §4)

Only 4/8/12/16/24/32/48dp.
- Recommended screen padding: 24dp
- Standard content gap: 16dp
- Hero inner padding: 20dp

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §4

## 4. Shape & Elevation (identical to DESIGN_SPEC.md §5)

| Element | Corner Radius |
|---------|---------------|
| Row | 12dp |
| Card | 18dp |
| Hero | 22dp |
| Bottom sheet top corners | 28dp |
| Chip | 999dp |
| FAB | 18dp |

Elevation: tonal contrast first. Max 2 shadow layers globally. Normal surface cards: 0–1dp equivalent. FAB/nav: 3–6dp equivalent.

**Domain-aware surface elevation rules:**
- Study surfaces: primary tonal separation
- Personal surfaces: tertiary tonal separation
- Work surfaces: workPrimary tonal separation

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §5

## 5. Motion Tokens (identical to DESIGN_SPEC.md §7)

| Token | Value | Use |
|-------|-------|-----|
| fast | 120ms | icon/check micro response |
| standard | 180ms | chips, tab, row press |
| emphasized | 300ms | sheet, hero transitions |
| settle | 350ms | completion/reveal |
| standardEasing | cubic-bezier(.2,.0,0,1) | enter/expand |
| emphasizedEasing | cubic-bezier(.05,.7,.1,1) | focus moments |
| exitEasing | cubic-bezier(.3,0,1,1) | dismiss |
| springTactile | dampingRatio=0.78, stiffness=520f | check/FAB press |
| springSoft | dampingRatio=0.9, stiffness=280f | celebration ring |

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §7

## 6. Deadline Urgency Ramp (identical to DESIGN_SPEC.md §6)

| State | Light | Dark |
|-------|-------|------|
| normal | surface2 + ink | surface2 + ink |
| soon | #F2D1A6 / on #4E3217 | #644823 / on #FFE4B9 |
| urgent | #F8DAD4 / on #45130D | #7F3026 / on #FFDAD4 |
| overdue | error role + warning icon + explicit word | error role + warning icon + explicit word |

Never convey deadline state with color alone.

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §6

## 7. Component State Specs

### 7.1 Buttons
- **Default:** 48dp min height, 14dp radius
- **Pressed:** 120ms scale 0.98 + tonal darken
- **Disabled:** 38% content, 12% container
- **Loading:** preserve width, replace label with 20dp spinner
- **Variants:** OutlinedButton, FilledTonalButton, TextButton, ExtendedFloatingActionButton (primary, Persian label "تسک جدید")

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.1

### 7.2 Cards
- **Default:** 0–1dp tonal separation
- **Pressed:** 180ms scale 0.985 and radius +2dp, then settle
- **Disabled:** reduce contrast, never use blur

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.2

### 7.3 Chips
- **Default:** 36dp height
- **Pressed:** 0.98 scale
- **Selected:** container role
- **Deadline chips:** urgency ramp + icon (AssistChip variant)

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.3

### 7.4 Inputs
- **Outlined:** 56dp min height, 14dp radius
- **Floating label**
- **Persistent helper/error region** (aria equivalent in Compose semantics)
- **Error:** keeps height reserved to prevent layout jump

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.4

### 7.5 Bottom Sheet
- **Modal M3 sheet**
- **Max width:** 390dp on phone
- **Top corners:** 28dp
- **Side padding:** 24dp
- **Drag handle:** 10dp
- **Enter:** 300ms emphasized
- **Dismiss:** 180ms exit

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.5

### 7.6 List Rows
- **Minimum target:** 48dp
- **Normal:** 56–72dp depending on content
- **Chevron:** always points left visually for forward navigation in RTL
- **Back arrow:** points right

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.6

### 7.7 Progress Ring
- **Minimum:** 92dp summary, 224dp hero
- **Stroke:** 9dp summary / 12dp hero
- **Fill direction:** right-to-left (Canvas does not inherit layout direction)
- **No radial gradients**

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.7

### 7.8 Navigation Bar
- **Visible height:** 72dp
- **M3 NavigationBar** restyled to paper surface, 4 items
- **Active destination:** uses primaryContainer

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.8

### 7.9 Empty States
- **Canvas ports** with currentColor mapping to `--p/--s/--t`
- Geometry ported 1:1 from 180x150 grid
- SVG sources in design package assets

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9.9, DECISIONS.md §5

## 8. Component Mapping to Phase 3 Screens

| Screen | Primary Components | Domain |
|--------|-------------------|--------|
| Today Hub | margin rule, hero next-event, habit rings, FAB, domain switcher, bottom nav | Study/Personal/Work |
| Tasks | task list, domain-filterable chips, FAB, empty state | All |
| Calendar | Jalali grid, week view, day agenda, bottom nav | All |
| More Hub | domain verticals, settings gateway | All |
| Study Vertical | courses list, vocab decks, review sessions, empty states | Study |
| Work Vertical | projects list, meeting notes, milestones | Work |
| AI Chat | user/AI bubbles, action card (3 actions), thinking dots, input bar, mode chip | All |
| AI Settings | model picker, proxy section, badge recommendations | All |
| Pomodoro | timer ring, session progress, start/stop | Study |
| Empty states | empty-state SVG illustrations | All |
| Settings | general, pomodoro, chelleh, vocab, AI, web-remote | All |
| Onboarding | welcome flow, feature highlights | All |

Every component references tokens from DESIGN_SPEC.md and domain accents from DOMAIN_ACCENTS.md.