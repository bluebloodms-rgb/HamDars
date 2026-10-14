# HamDars — Visual Design Specification

## 1. Direction & Mood

**Direction:** حاشیه‌نویس (study notebook)
**Mood:** آرام · کاغذی · دقیق

The app is a tidy digital study notebook. Warm paper canvas + dark ink + green study marks + restrained terracotta warnings. The right margin rule is the only persistent decorative signature.

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN.md` §3–§10

## 2. Color Philosophy

| Domain | Accent Role | Light | Dark |
|--------|-------------|-------|------|
| Study  | primary (existing) | #315A4A | #9ED2B8 |
| Personal | tertiary (existing) | #6C657A | #C9C0D5 |
| Work   | slate-indigo (new accent) | #3A4F6A | #7BA8D4 |

- Core HamDarsTheme palette (DESIGN_SPEC.md §2) is **unchanged**
- Domain accents are **additive extensions** — new role names only, applied via domain-aware surfaces
- Full contrast verification in `DOMAIN_ACCENTS.md`

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §2, `docs/04-visual/DOMAIN_ACCENTS.md`

## 3. Mood Tokens

- **Canvas (paper):** light #F7F3EB / dark #171A18 (DESIGN_SPEC.md `background`)
- **Ink hierarchy:** onSurface → onSurfaceVariant → outline → outlineVariant
- **Margin rule:** 4dp right-edge rule + 8dp ticks at timeline moments (HamMarginRule)
- **Single focal point per screen** — Today owns the next event hero

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §1, §8

## 4. Motion

M3 tokens from DESIGN_SPEC.md §7 — tactile, fast, no gradients:

| Token | Value | Use |
|-------|-------|-----|
| fast | 120ms | icon/check micro response |
| standard | 180ms | chips, tab, row press |
| emphasized | 300ms | sheet, hero transitions |
| settle | 350ms | completion/reveal |

Easings: standardEasing, emphasizedEasing, exitEasing; springTactile (check/FAB), springSoft (celebration ring)

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §7

## 5. Accessibility

- **WCAG AA** for all text pairs in both themes (verified in DOMAIN_ACCENTS.md)
- **Minimum 48dp** interactive targets (DESIGN_SPEC.md §9, §11)
- **fontScale 130% verification** — per-screen sweep inside the mandated loop (DESIGN_SPEC.md §11, audit GAP-5)
- **RTL is semantic**, not just mirrored drawing:
  - Saturday is rightmost column
  - Progress fill direction is RTL (right-to-left)
  - Swipe direction is mirrored
  - Margin rule on start edge (right in RTL)
  - FAB at bottom-left (physical left in RTL)
  - Bubbles: user start-side (right), AI end-side (left)
  - Action card grid: primary rightmost (first in DOM = rightmost in forced RTL)

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §11

## 6. Guardrails

- No glassmorphism, blur, 3D, gradients as main identity, heavy shadowing
- Vazirmatn only (DESIGN_SPEC.md §3)
- Modest corners: 12dp rows, 18dp cards, 22dp heroes, 999dp chips (DESIGN_SPEC.md §5)
- FAB bottom-left in RTL
- Saturday rightmost weekly column
- Persian digits everywhere; Jalali dates ISO format (yyyy-MM-dd)
- Day-of-week 0=Saturday..6=Friday

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN.md` §11–§20, DESIGN_SPEC.md §11

## 7. RTL-Prone Element Checklist (Per Screen)

Each screen must be walked against its mockup PNG in `docs/design/reference/` for these elements:

| Element | RTL Behavior | Verification |
|---------|--------------|--------------|
| Margin rule | Right edge (start side) | Visual + accessibility tree |
| FAB position | Bottom-left (physical left) | Visual + accessibility tree |
| Timeline inset | Start-side alignment | Visual |
| Bubble sides | User right / AI left | Visual + accessibility tree |
| Action card grid | Primary rightmost (DOM order) | Visual + accessibility tree |
| Progress fill | Right-to-left (Canvas does not inherit layout direction) | Visual |

Reference: `docs/design/DESIGN_PACKAGE_AUDIT.md` GAP-4, DESIGN_SPEC.md §11

## 8. Component State Summary

| Component | Key Specs |
|-----------|-----------|
| Buttons | Outlined/Tonal/Primary FAB, 48dp min, disabled 38%/12%, loading spinner |
| Cards | Tonal separation 0–1dp, pressed radius +2dp, 180ms settle |
| Chips | 36dp height, selected uses container role, deadline chips use urgency ramp |
| Inputs | Outlined 56dp, floating label, persistent error region |
| Bottom sheets | M3 modal, max width 390dp, 28dp top corners, 300ms enter |
| List rows | 48dp min target, chevron points left visually in RTL |
| Progress rings | 92dp summary / 224dp hero, stroke 9dp/12dp, fills RTL, no gradients |
| Navigation bar | 72dp height, active uses primaryContainer |

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §9

## 9. Grounding

Every design decision in this document explicitly references:
- The audited design package at `docs/design/HamDars_Hashiynevis_Design_Package/`
- Its mockup reference PNGs at `docs/design/reference/`
- DESIGN_SPEC.md token definitions
- DECISIONS.md for deliberate deviations

No token values are invented; all colors, type, spacing, shape, elevation, and motion tokens come from DESIGN_SPEC.md. Domain accents are the only additive extension.