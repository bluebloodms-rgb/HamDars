# HamDars — tldraw Board Reference

## 1. Board Identity

| Property | Value |
|----------|-------|
| **Board ID** | `hamdars-visual-system-2026-10-14` |
| **URL** | `https://tldraw.com/r/hamdars-visual-system-2026-10-14` (internal MCP export path) |
| **Export Path** | `docs/04-visual/tldraw-export.json` |
| **Created** | 2026-10-14 |
| **Purpose** | Visual design system reference board for حاشیه‌نویس direction |

## 2. Board Contents

The board contains the following organized sections:

### 2.1 Color Palette Swatches
- Full M3 tonal palette (11 light + 11 dark roles from DESIGN_SPEC.md §2)
- Domain accent extensions (Study primary, Personal tertiary, Work slate-indigo)
- WCAG contrast annotations (AA/AAA badges) linked to DOMAIN_ACCENTS.md tables
- Urgency ramp (normal/soon/urgent/overdue) with both themes

### 2.2 Typography Scale Diagram
- All 12 tokens from DESIGN_SPEC.md §3 (displayLarge → labelSmall + numeralHero)
- Vazirmatn specimens at each size/weight/line-height
- Persian + Latin sample text at each token
- Font scale 130% comparison row

### 2.3 Spacing Grid
- 4/8/12/16/24/32/48dp grid visualization
- Screen padding (24dp), content gap (16dp), hero inner (20dp)
- Component spacing mappings (card gaps, list row padding, sheet margins)

### 2.4 Shape & Elevation Reference
| Element | Radius | Elevation |
|---------|--------|-----------|
| Row | 12dp | 0–1dp tonal |
| Card | 18dp | 0–1dp tonal |
| Hero | 22dp | 0–1dp tonal |
| Bottom sheet top | 28dp | 3–6dp |
| Chip | 999dp | 0–1dp tonal |
| FAB | 18dp | 3–6dp |

### 2.5 Motion Token Timeline
- fast (120ms) — icon/check micro response
- standard (180ms) — chips, tab, row press
- emphasized (300ms) — sheet, hero transitions
- settle (350ms) — completion/reveal
- Easing curves: standardEasing, emphasizedEasing, exitEasing
- Spring specs: springTactile (damping=0.78, stiffness=520), springSoft (damping=0.9, stiffness=280)

### 2.6 Component State Specimens
Each component shown in: default, pressed, disabled, loading (where applicable)
- Buttons: Outlined, FilledTonal, Text, ExtendedFAB (primary, label "تسک جدید")
- Cards: default, pressed (radius +2dp), disabled
- Chips: AssistChip, FilterChip, InputChip, HamDeadlineChip (urgency ramp)
- Inputs: OutlinedTextField (default, focused, error, disabled)
- Bottom Sheets: modal, max-width 390dp, 28dp top corners
- List Rows: 48dp min, chevron left (RTL forward), back arrow right
- Progress Rings: 92dp summary (9dp stroke), 224dp hero (12dp stroke), RTL fill
- Navigation Bar: 72dp, 4 items, active = primaryContainer

### 2.7 Screen Thumbnails with RTL Annotations
All 12 Phase 3 screens from `docs/design/reference/` placed with RTL callouts:
- 01-today.png — margin rule right, FAB left, timeline start-order
- 02-timetable.png — Saturday rightmost, progress RTL
- 03-tasks.png — margin rule right, FAB left, chips start-order
- 04-task-form.png — input direction, action order
- 05-vocab-decks.png — text right-aligned, margin rule
- 06-vocab-deck.png — list RTL, counter chips
- 07-vocab-bulk-add.png — textarea RTL, preview table
- 08-vocab-review.png — flashcard flip, button order
- 09-pomodoro.png — ring RTL fill, FAB left
- 10-weekly-report.png — columns RTL, progress RTL
- 11-more.png — domain switcher, settings list RTL
- 12-onboarding.png — headline right, FAB left
- 13-16-empty-*.png — geometry mirrored, Persian digits
- 17-component-gallery.png — component states reference
- 18-chat.png — **critical**: bubbles user right/AI left, action card primary rightmost
- 19-ai-settings.png — search RTL, radio trailing, proxy sub-screen

### 2.8 Domain Accent Mapping
Visual mapping showing:
- Study → primary (#315A4A / #9ED2B8) + primaryContainer
- Personal → tertiary (#6C657A / #C9C0D5) + tertiaryContainer
- Work → workPrimary (#3A4F6A / #7BA8D4) + workPrimaryContainer
- Container/on roles with WCAG badges

## 3. Generation

### 3.1 Via MCP (Preferred)
```bash
# Initialize board via tldraw MCP
# Board ID: hamdars-visual-system-2026-10-14
# Populate with sections 2.1–2.8 above
# Export to docs/04-visual/tldraw-export.json
```

### 3.2 Fallback: Manual Sketch/Figma Export
If MCP connection fails:
1. Create board manually in Sketch/Figma using the structure above
2. Export as JSON (tldraw-compatible format)
3. Save to `docs/04-visual/tldraw-export.json`
4. Record the manual export path and tool used in this file

**Fallback record (if used):**
- Tool: [Sketch/Figma/Other]
- Export date: [YYYY-MM-DD]
- Exporter: [Name]
- File: `docs/04-visual/tldraw-export.json`

## 4. Verification

The board export must:
- [ ] Exist at `docs/04-visual/tldraw-export.json`
- [ ] Be valid JSON parseable by tldraw
- [ ] Contain all 8 sections (2.1–2.8)
- [ ] Reference mockup PNGs from `docs/design/reference/`
- [ ] Match token values from DESIGN_SPEC.md exactly
- [ ] Include WCAG annotations from DOMAIN_ACCENTS.md

## 5. Maintenance

- Board is the **visual reference of record** for the design system
- Update when DESIGN_SPEC.md tokens change
- Regenerate export after any token/decision change
- Commit export alongside design doc changes

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md`, `docs/04-visual/VISUAL_DESIGN.md`, `docs/04-visual/DESIGN_SYSTEM.md`, `docs/04-visual/DOMAIN_ACCENTS.md`, `docs/04-visual/SCREEN_INVENTORY.md`