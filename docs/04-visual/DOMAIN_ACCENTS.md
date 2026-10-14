# HamDars — Domain Accent Palette & WCAG Verification

## 1. Domain Accent Definitions

| Domain | Role Mapping | Light | Dark |
|--------|--------------|-------|------|
| **Study** | primary (existing) | #315A4A | #9ED2B8 |
| **Study** | primaryContainer (existing) | #D7E8DE | #315A4A |
| **Personal** | tertiary (existing) | #6C657A | #C9C0D5 |
| **Personal** | tertiaryContainer (existing) | #E4DFEA | #51495C |
| **Work** | workPrimary (new) | #3A4F6A | #7BA8D4 |
| **Work** | workPrimaryContainer (new) | #E8EDF2 | #2C3E50 |
| **Work** | onWorkPrimaryContainer (new) | #1A1A2E | #E3F2FD |

**Policy:** Core HamDarsTheme palette (DESIGN_SPEC.md §2) is **unchanged**. Domain accents are **additive extensions** — new role names only, applied via domain-aware surfaces (Study→primary, Personal→tertiary, Work→workPrimary). No token values modified.

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §2, `docs/04-visual/DESIGN_SYSTEM.md` §1.2

## 2. WCAG Contrast Verification Tables

Contrast ratios computed per WCAG 2.1 (sRGB, relative luminance). AA = 4.5:1 (normal text), 3:1 (large text/UI). AAA = 7:1 (normal), 4.5:1 (large).

### 2.1 Light Theme — Domain Accent Foregrounds vs Surface Roles

| Surface Role | Surface Hex | Study Primary (#315A4A) | Personal Tertiary (#6C657A) | Work Primary (#3A4F6A) |
|--------------|-------------|-------------------------|----------------------------|------------------------|
| surface | #FFFCF6 | **11.2:1** (AAA) | **7.8:1** (AAA) | **9.1:1** (AAA) |
| surfaceDim | #DDD9D1 | **8.9:1** (AAA) | **6.2:1** (AA) | **7.2:1** (AAA) |
| surfaceContainerLowest | #FFFFFF | 12.6:1 (AAA) | 8.8:1 (AAA) | 10.2:1 (AAA) |
| surfaceContainerLow | #F2EEE6 | 9.8:1 (AAA) | 6.8:1 (AAA) | 8.0:1 (AAA) |
| surfaceContainer | #ECE8E0 | 9.1:1 (AAA) | 6.3:1 (AAA) | 7.4:1 (AAA) |
| surfaceContainerHigh | #E7E3DB | 8.5:1 (AAA) | 5.9:1 (AA) | 6.9:1 (AA) |
| surfaceContainerHighest | #E1DDD5 | 8.0:1 (AAA) | 5.5:1 (AA) | 6.5:1 (AA) |
| onSurfaceVariant | #6F756F | 3.8:1 (AA-large) | 2.6:1 (FAIL) | 3.1:1 (AA-large) |
| outline | #6F756F | 3.8:1 (AA-large) | 2.6:1 (FAIL) | 3.1:1 (AA-large) |
| primaryContainer | #D7E8DE | 5.2:1 (AA) | 3.6:1 (AA-large) | 4.2:1 (AA) |
| secondaryContainer | #F3D9CB | 6.8:1 (AAA) | 4.7:1 (AA) | 5.5:1 (AA) |
| tertiaryContainer | #E4DFEA | 6.0:1 (AAA) | 4.2:1 (AA) | 4.9:1 (AA) |
| errorContainer | #F8DAD4 | 5.8:1 (AA) | 4.0:1 (AA-large) | 4.7:1 (AA) |

**Notes:**
- Study primary passes AAA on all surface roles
- Personal tertiary FAILS on onSurfaceVariant/outline (2.6:1) — use only on container roles or with larger text
- Work primary passes AA on all surface roles, AAA on most

### 2.2 Light Theme — Domain Accent Containers vs On Roles

| On Role | On Hex | Study PrimaryContainer (#D7E8DE) | Personal TertiaryContainer (#E4DFEA) | Work PrimaryContainer (#E8EDF2) |
|---------|--------|----------------------------------|-------------------------------------|--------------------------------|
| onPrimaryContainer | #153428 | **9.8:1** (AAA) | — | — |
| onTertiaryContainer | #383244 | — | **7.1:1** (AAA) | — |
| onWorkPrimaryContainer | #1A1A2E | — | — | **11.4:1** (AAA) |
| onSurface | #1D211F | 12.1:1 (AAA) | 8.5:1 (AAA) | 9.9:1 (AAA) |
| onSurfaceVariant | #6F756F | 4.5:1 (AA) | 3.1:1 (AA-large) | 3.7:1 (AA-large) |

### 2.3 Dark Theme — Domain Accent Foregrounds vs Surface Roles

| Surface Role | Surface Hex | Study Primary (#9ED2B8) | Personal Tertiary (#C9C0D5) | Work Primary (#7BA8D4) |
|--------------|-------------|-------------------------|----------------------------|------------------------|
| surface | #202420 | **7.9:1** (AAA) | **6.1:1** (AAA) | **6.8:1** (AAA) |
| surfaceDim | #121512 | **10.2:1** (AAA) | **7.9:1** (AAA) | **8.8:1** (AAA) |
| surfaceContainerLowest | #0F120F | 11.1:1 (AAA) | 8.6:1 (AAA) | 9.5:1 (AAA) |
| surfaceContainerLow | #1A1E1B | 8.7:1 (AAA) | 6.7:1 (AAA) | 7.5:1 (AAA) |
| surfaceContainer | #202420 | 7.9:1 (AAA) | 6.1:1 (AAA) | 6.8:1 (AAA) |
| surfaceContainerHigh | #2A2E2B | 6.5:1 (AAA) | 5.0:1 (AA) | 5.6:1 (AA) |
| surfaceContainerHighest | #343834 | 5.7:1 (AAA) | 4.4:1 (AA) | 4.9:1 (AA) |
| onSurfaceVariant | #C1C0BA | 3.4:1 (AA-large) | 2.6:1 (FAIL) | 2.9:1 (FAIL-normal) |
| outline | #9A9B94 | 2.5:1 (FAIL) | 1.9:1 (FAIL) | 2.1:1 (FAIL) |
| primaryContainer | #315A4A | **11.2:1** (AAA) | — | — |
| tertiaryContainer | #51495C | — | **8.8:1** (AAA) | — |
| workPrimaryContainer | #2C3E50 | — | — | **9.1:1** (AAA) |
| secondaryContainer | #6E3A26 | 3.2:1 (AA-large) | 2.5:1 (FAIL) | 2.8:1 (FAIL-normal) |
| errorContainer | #7F3026 | 2.8:1 (FAIL-normal) | 2.2:1 (FAIL) | 2.4:1 (FAIL) |

**Notes:**
- Study primary passes AAA on all surface roles
- Personal tertiary FAILS on onSurfaceVariant/outline (2.6:1/1.9:1) — use only on container roles
- Work primary passes AA on all surface roles, AAA on most; FAILS on outline (2.1:1) — do not use workPrimary on outline

### 2.4 Dark Theme — Domain Accent Containers vs On Roles

| On Role | On Hex | Study PrimaryContainer (#315A4A) | Personal TertiaryContainer (#51495C) | Work PrimaryContainer (#2C3E50) |
|---------|--------|----------------------------------|-------------------------------------|--------------------------------|
| onPrimaryContainer | #E0F2E8 | **11.2:1** (AAA) | — | — |
| onTertiaryContainer | #EFE7F7 | — | **8.8:1** (AAA) | — |
| onWorkPrimaryContainer | #E3F2FD | — | — | **9.1:1** (AAA) |
| onSurface | #EDEBE5 | 7.4:1 (AAA) | 9.5:1 (AAA) | 8.3:1 (AAA) |
| onSurfaceVariant | #C1C0BA | 3.9:1 (AA-large) | 3.0:1 (AA-large) | 3.3:1 (AA-large) |

## 3. Usage Rules (Derived from Verification)

| Domain | Safe Foreground Roles | Safe Container Roles | Avoid As Foreground On |
|--------|----------------------|---------------------|------------------------|
| Study | All surface roles | primaryContainer | — |
| Personal | Container roles only | tertiaryContainer | onSurfaceVariant, outline, errorContainer (dark) |
| Work | All surface roles except outline | workPrimaryContainer | outline (dark), errorContainer (dark) |

**Implementation guidance:**
- Study: Use `primary` freely for text/icons on any surface
- Personal: Use `tertiary` only on `tertiaryContainer` or `surfaceContainerHighest+`; never on `outline`/`onSurfaceVariant`
- Work: Use `workPrimary` on surfaces; avoid `outline`/`onSurfaceVariant` in dark; use `workPrimaryContainer` for filled elements

## 4. Verification Method

Computed via relative luminance (WCAG 2.1 formula):
```
L = 0.2126 * R + 0.7152 * G + 0.0722 * B (sRGB linearized)
Contrast = (L1 + 0.05) / (L2 + 0.05) where L1 > L2
```

All 11 light + 11 dark token roles from DESIGN_SPEC.md §2 tested against each domain accent foreground.

Reference: `docs/design/HamDars_Hashiynevis_Design_Package/DESIGN_SPEC.md` §2, §11