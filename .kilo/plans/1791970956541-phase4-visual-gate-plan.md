# Phase 4 — Visual Gate Plan

**Owner:** implementation agent
**Phase:** 4 (Visual Gate)
**Depends on:** commit 626d321 (Phase 3 UX/IA complete)
**Entrance criteria:** Phase 3 deliverables (INFORMATION_ARCHITECTURE.md, USER_FLOWS.md, UX_CONTRACT.md, UX_DECISIONS.md) exist and are grounded in the audited design package.

## 1. Goal

Create the Phase 4 Visual Gate deliverables: a complete visual design system specification grounded in the shipped «حاشیه‌نویس» design package, with domain-accent tokens, screen inventory, and tldraw board reference. After execution, Phase 4 must pass the same gates as Phase 3: unit tests green, `audit_strings.py` exit 0, both builds green, install + 0 FATAL on device, and commit + push.

## 2. Acceptance criteria — Phase 4 done when ALL hold

1. `docs/04-visual/` exists with 5 deliverables:
   - **VISUAL_DESIGN.md** — overall visual design specification (direction, mood, color philosophy, motion, accessibility)
   - **DESIGN_SYSTEM.md** — design system tokens (color, type, spacing, shape, elevation, motion) + component state specs
   - **SCREEN_INVENTORY.md** — screen inventory mapping every Phase 3 screen to its mockup reference, component breakdown, and visual acceptance criteria
   - **DOMAIN_ACCENTS.md** — domain accent palette (Study=primary, Personal=tertiary, Work=new slate-indigo) with WCAG AA/AAA verification tables
   - **TLDRAW_BOARD.md** — tldraw board reference (board ID, URL, export path) for the visual design system board
2. Domain accents are the **only new palette work** — no changes to the core HamDarsTheme color scheme from DESIGN_SPEC.md; accents are additive extensions applied via domain-aware surfaces
3. All 5 deliverables reference the audited design package at `docs/design/HamDars_Hashiynevis_Design_Package/` and its reference PNGs at `docs/design/reference/`
4. `DECISIONS.md` updated with any new visual design decisions
5. `FEEDBACK_LOG.md` updated with Phase 4 exit review entry
6. `bash tooling/verify.sh` exits 0
7. Gates green: unit + audit 0 + both builds + install + 0 FATAL + AppClock grep; commit + push

## 3. Work items, in commit order

### 4.0 Commit this instruction list

- Append Phase 4 instruction list to `docs/TODO.md` and commit
- Commit message: `docs(todo): append Phase 4 visual gate instruction list`

### 4.1 Author `docs/04-visual/VISUAL_DESIGN.md`

Overall visual design specification grounded in the shipped package:

- Direction: **حاشیه‌نویس** (study notebook) — mood: آرام · کاغذی · دقیق
- Color philosophy: primary = #315A4A (Study), tertiary = #6C657A (Personal), slate-indigo = #3A4F6A for Work
- Mood tokens: warm paper canvas (#F7F3EB light / #171A18 dark), ink-like hierarchy, single margin rule
- Motion: M3 tokens from DESIGN_SPEC §7; tactile, fast, no gradients
- Accessibility: WCAG AA for all text pairs in both themes (verified via DOMAIN_ACCENTS.md); minimum 48dp interactive targets; fontScale 130% verification; RTL: Saturday rightmost; progress fills right-to-left; swipe direction mirrored
- Guardrails: No glassmorphism, blur, 3D, gradients as main identity, heavy shadowing; Vazirmatn only; modest corners (12dp rows, 18dp cards, 22dp heroes, 999dp chips); FAB bottom-left in RTL; Saturday rightmost weekly column
- Persian digits everywhere; Jalali dates ISO format (yyyy-MM-dd); Day-of-week 0=Saturday..6=Friday
- RTL-prone element checklist per screen (mirroring the audit's walk): margin-rule, FAB position, timeline inset, bubble sides, action-card grid, progress direction
- Component state summary: buttons (outlined/tonal/fab), cards, chips, inputs, bottom sheets, list rows, progress rings, navigation bar
- Every design decision explicitly references the audited package at `docs/design/HamDars_Hashiynevis_Design_Package/` and its mockup reference PNGs at `docs/design/reference/`

### 4.2 Author `docs/04-visual/DESIGN_SYSTEM.md`

Design system tokens + component state specs, mirroring DESIGN_SPEC.md with code-level mappings:

- **Color tokens** — extended with domain accents (additive, not replacing existing):
  - Study: primary #315A4A (already in DESIGN_SPEC.md light/dark) + primaryContainer #D7E8DE / #315A4A
  - Personal: tertiary #6C657A (already in DESIGN_SPEC.md) + tertiaryContainer #E4DFEA / #51495C
  - Work: new slate-indigo #3A4F6A (light) / #7BA8D4 (dark) — added as accent roles; containers #E8EDF2 / #2C3E50
  - AA/AAA contrast tables against surface roles in both themes
- **Type scale** — identical to DESIGN_SPEC.md §3 (no new values)
- **Spacing** — identical to DESIGN_SPEC.md §4 (no new values)
- **Shape / elevation** — identical to DESIGN_SPEC.md §5 (no new values); add domain-aware surface elevation rules
- **Motion tokens** — identical to DESIGN_SPEC.md §7 (no new values)
- **Component state specs** — map each Phase 3 component to its token role and visual treatment:
  - Buttons: outlined/tonal/primary FAB, disabled contrast, loading spinner
  - Cards: tonal separation, pressed radius +2dp
  - Chips: 36dp height, selected container role, deadline chips use urgency ramp
  - Inputs: outlined 56dp, floating label, persistent error
  - Bottom sheet: M3 modal, max width 390dp, 28dp top corners
  - List rows: 48dp min target, chevron points left visually in RTL
  - Progress ring: minimum 92dp summary / 224dp hero, stroke 9dp/12dp, fills right-to-left, no radial gradients
  - Navigation bar: 72dp visible height, active destination uses primaryContainer
  - Empty states: Canvas ports with currentColor mapping to `--p/--s/--t`
- Every token and spec references the audited package

### 4.3 Author `docs/04-visual/SCREEN_INVENTORY.md`

Screen inventory mapping every Phase 3 screen to its mockup reference, component breakdown, and visual acceptance criteria per screen. Based on INFORMATION_ARCHITECTURE.md:

| Screen | Route | Mockup | Component Breakdown | Visual Acceptance Criteria |
|--------|-------|--------|--------------------|----------------------------|
| Today Hub | today | 01-today.png | margin rule, hero next-event, habit rings, FAB bottom-left, domain switcher, bottom nav | RTL: margin rule right edge, FAB physical left, timeline start-order, bubbles: user start-side (right), AI end-side (left) |
| Tasks | tasks | 03-tasks.png | task list, domain-filterable chips, FAB, empty state | RTL: margin rule, FAB left, chips start-order, action icons |
| Calendar | calendar | 02-timetable.png | Jalali grid, week view, day agenda, bottom nav | RTL: Saturday rightmost, progress RTL fill |
| More Hub | more | 11-more.png | domain verticals (Study/Work/Personal), settings gateway | RTL: domain switcher dropdown, Saturday rightmost |
| Study Vertical | courses/vocab | 05-vocab-decks.png / 13-empty-courses.png | courses list, vocab decks, review sessions, empty states | RTL: text right-aligned, margin rule, FAB left |
| Work Vertical | projects/meetings | 17-component-gallery.png | projects list, meeting notes, milestones | RTL: progress fill direction, margin rule |
| AI Chat | chat | 18-chat.png | user bubbles, AI bubbles, action card (3 actions), thinking dots, input bar, mode chip | **Critical RTL**: bubbles user right/AI left, action card primary rightmost, progress RTL, margin rule |
| AI Settings | ai-settings | 19-ai-settings.png | model picker, proxy section, badge recommendations | RTL: search field direction, radio trailing mark |
| Pomodoro | pomodoro | 09-pomodoro.png | timer ring, session progress, start/stop | RTL: progress ring fills right-to-left, FAB left |
| Empty states | various | 13-16-empty-*.png | empty-state SVG illustrations | RTL: geometry mirrors correctly, Persian digits |
| Settings | settings | 11-more.png (settings sub-section) | general, pomodoro, chelleh, vocab, AI, web-remote | RTL: list navigation order, margin rule |
| Onboarding | onboarding | 12-onboarding.png | welcome flow, feature highlights | RTL: headline alignment, FAB position |

Each screen entry references its PNG in `docs/design/reference/` and its component tokens from DESIGN_SPEC.md.

### 4.4 Author `docs/04-visual/DOMAIN_ACCENTS.md`

Domain accent palette with Study=primary, Personal=tertiary, Work=new slate-indigo, with WCAG AA/AAA contrast verification tables:

- **Study** = primary (#315A4A light / #9ED2B8 dark) — already in DESIGN_SPEC.md, no new values
- **Personal** = tertiary (#6C657A light / #C9C0D5 dark) — already in DESIGN_SPEC.md, no new values
- **Work** = new slate-indigo:
  - Light: #3A4F6A
  - Dark: #7BA8D4
  - PrimaryContainer: #E8EDF2 (light) / #2C3E50 (dark)
  - OnPrimaryContainer: #1A1A2E (light) / #E3F2FD (dark)
- **WCAG contrast verification tables** — for both light and dark themes, every surface role tested against domain accent foreground:

| Role | Light Luminance | Accent Luminance | Ratio | WCAG |
|---|---|---|---|---|
| surface on Study primary | ... | ... | ... | AA/AAA |
| onSurfaceVariant on Work dark | ... | ... | ... | AA/AAA |
| ... | ... | ... | ... | ... |

- Verification performed against all 11 light + 11 dark token roles from DESIGN_SPEC.md §2
- Only additive extensions; core HamDarsTheme unchanged

### 4.5 Create tldraw board via MCP for the visual design system; export and record in TLDRAW_BOARD.md

- Initialize tldraw board via MCP with:
  - Board ID: `hamdars-visual-system-2026-10-14`
  - URL: internal tldraw MCP export path
  - Export path: `docs/04-visual/tldraw-export.json`
- Board contains:
  - Color palette swatches (full token set + domain accents)
  - Typography scale diagram
  - Spacing grid (4/8/12/16/24/32/48dp)
  - Shape/elevation reference (row 12dp, card 18dp, hero 22dp, chip 999dp, FAB 18dp)
  - Motion token timeline (fast 120ms / standard 180ms / emphasized 300ms / settle 350ms)
  - Component state specimens (buttons, cards, chips, inputs, bottom sheets, list rows, progress rings)
  - Screen thumbnails from `docs/design/reference/` with RTL annotations
  - Domain accent mapping (Study→primary, Personal→tertiary, Work→slate-indigo)
- Export recorded in `TLDRAW_BOARD.md` with board ID, URL, export path, and generation command

### 4.6 Update `DECISIONS.md` with any Phase 4 visual decisions

Add entries for:
- Domain accent palette addition (Study=primary, Personal=tertiary, Work=slate-indigo) — explicitly noted as additive extensions, no core theme changes
- RTL walk precedent: margin-rule right edge, FAB bottom-left, progress RTL direction, bubble sides, action-card grid primary rightmost — documented so future sessions inherit the walk rather than re-discovering it
- 130% font scale sweep: documented as verification step within the per-screen loop the package already mandates (GAP-5 from audit)
- Modal confirmation inheritance: re-record that modal confirmation inherits chat action card's three-column grid ( §9 ), deliberate decision not assumption
- If any new decisions emerge from the 5 deliverables, add them with full reasoning per the file's convention

### 4.7 Update `FEEDBACK_LOG.md` with Phase 4 exit review entry

Entry format per AGENTS.md session discipline:

```
## Phase 4 — Visual Gate Exit Review (2026-10-14)

**Acceptance:** all 5 deliverables green, verify.sh exit 0, gates PASS.

**Deliverables created:**
- docs/04-visual/VISUAL_DESIGN.md — visual design specification
- docs/04-visual/DESIGN_SYSTEM.md — design system tokens + component states
- docs/04-visual/SCREEN_INVENTORY.md — screen inventory with mockup references
- docs/04-visual/DOMAIN_ACCENTS.md — domain accent palette + WCAG verification
- docs/04-visual/TLDRAW_BOARD.md — tldraw board reference

**Domain accents:** Study=primary(#315A4A), Personal=tertiary(#6C657A), Work=slate-indigo(#3A4F6A/#7BA8D4) — additive only, no core theme changes.

**RTL walk:** documented per-screen (mirrors audit GAP-4 walk), no new code changes.

**130% font scale:** verification step inside mandated per-screen loop (GAP-5).

**No new dependencies:** zero new libraries; tldraw via MCP only.

**GAP mapping:** GAP-1..GAP-5 from audit all resolved or documented as non-blocking.

**Next Phase gate:** Phase 5 — ???
```

### 4.8 Run `bash tooling/verify.sh`; confirm PASS

Execute the verification script and ensure exit 0. This validates:
1. All deliverable tooling is tracked by git
2. Scripts are syntactically valid and executable
3. `audit_strings.py` exits 0 (Persian/Arabic string discipline)
4. `testDebugUnitTest --offline` green (unit tests pass)
5. Build assertions (both release and debug)

### 4.9 Commit: `docs(visual): establish phase 4 visual design, design system, and screen inventory`

- Commit all files in `docs/04-visual/`
- Commit updates to `DECISIONS.md` and `FEEDBACK_LOG.md`
- Commit the TODO.md append
- Push to upstream

## 4. Risks and mitigation

| Risk | Mitigation |
|---|---|
| Design package tokens drift from shipped theme | All tokens in deliverables explicitly reference DESIGN_SPEC.md values; verify.sh audit_strings.py runs clean |
| RTL bugs slip through visual inspection | Per-screen RTL walk documented in VISUAL_DESIGN.md and SCREEN_INVENTORY.md before any polish; each screen's RTL-prone elements checked against mockups |
| Domain accents conflict with existing palette | Accents are additive extensions with new role names (#3A4F6A/#7BA8D4); core HamDarsTheme tokens unchanged; contrast tables in DOMAIN_ACCENTS.md verify AA/AAA |
| tldraw MCP connection fails | TLDRAW_BOARD.md records board ID/URL/export path; if MCP unavailable, manual Sketch/Figma export documented as fallback |
| verify.sh fails on fresh clone | All scripts and tooling already tracked by git from Phase 3; new files (VISUAL_DESIGN.md etc.) committed and pushed; audit_strings.py passes on existing codebase |

## 5. Dependencies already satisfied (from Phase 3)

- Design package audited at `docs/design/DESIGN_PACKAGE_AUDIT.md` — verdict: implementable after named fixes
- 19 mockup reference PNGs generated at `docs/design/reference/` via `render_mockups.py`
- Phase 3 UX/IA complete: INFORMATION_ARCHITECTURE.md, USER_FLOWS.md, UX_CONTRACT.md, UX_DECISIONS.md
- DECISIONS.md already has 13 documented decisions with full reasoning
- FEEDBACK_LOG.md exists for session exit reviews
- audit_strings.py discipline verified: 0 Arabic characters, 0 banned jargon, 0 English filler, ZWNJ correct
- AppClock is the only source of now() — confirmed via grep pre-commit
- Services-only writes pattern observed — no DAO touches from AI/WebRemote

## 6. Open questions resolved within plan

- **Domain accent colors:** Study=primary (already in spec), Personal=tertiary (already in spec), Work=new slate-indigo (#3A4F6A / #7BA8D4) — added as accent roles only
- **New token values:** Zero new values; all domain accents are extensions of existing DESIGN_SPEC.md palette roles
- **TLDRAW board:** board recorded via MCP; if MCP unavailable, manual export documented in TLDRAW_BOARD.md
- **RTL walk:** fully documented per-screen; no code changes needed in Phase 4 itself
- **130% font scale:** documented as verification step, not a new design decision

## 7. Success path summary

1. Append Phase 4 instruction list to TODO.md + commit
2. Create `docs/04-visual/` + 5 deliverable files
3. Update DECISIONS.md with new decisions
4. Update FEEDBACK_LOG.md with exit review
5. Run verify.sh → exit 0
6. Commit + push all changes

All deliverables grounded in the audited «حاشیه‌نویس» design package; zero new token values; domain accents additive only; RTL walk precedes polish; verification passes cleanly.