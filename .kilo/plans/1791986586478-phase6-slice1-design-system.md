# Phase 6 Slice 1 — Foundation & Design System Implementation Plan

## Objective
Complete Slice 1: Foundation & Design System Components per `docs/05-tech/IMPLEMENTATION_PLAN.md` §28-55.

**Current State:** Most core components exist but lack full variant coverage and domain-aware theming.

## Work Breakdown

### 1. Domain-Aware HamTheme (Theme.kt)
**File:** `app/src/main/java/com/hamdars/app/ui/theme/Theme.kt`

**Tasks:**
- Add `workPrimary`, `workPrimaryContainer`, `onWorkPrimaryContainer` to both LightColors and DarkColors per DOMAIN_ACCENTS.md
  - Light: workPrimary=#3A4F6A, workPrimaryContainer=#E8EDF2, onWorkPrimaryContainer=#1A1A2E
  - Dark: workPrimary=#7BA8D4, workPrimaryContainer=#2C3E50, onWorkPrimaryContainer=#E3F2FD
- Extend `HamdarsTheme` to expose domain accent roles via CompositionLocal or extension functions
- Add `HamDomain` enum (STUDY, WORK, PERSONAL) for type-safe domain reference

**Verification:** Unit test token resolution for all three domains in both themes.

---

### 2. HamButton Variants Enhancement (HamButton.kt)
**File:** `app/src/main/java/com/hamdars/app/ui/kit/ham/HamButton.kt`

**Current:** Filled, Tonal, Text, Icon variants

**Add:**
- `HamButtonVariant.Primary` — `primary` background, `onPrimary` content (Study domain)
- `HamButtonVariant.Secondary` — `secondary` background, `onSecondary` content (terracotta)
- `HamButtonVariant.Tertiary` — `tertiary` background, `onTertiary` content (Personal domain)
- `HamButtonVariant.Outlined` — `outline` border, `primary` content
- Domain-aware factory: `HamButton(domain: HamDomain, ...)` auto-selects variant

**Preserve:** Existing loading state, icon support, RTL semantics, haptics via `hamPress`.

**Verification:** Preview entries for all 8 variants in both themes.

---

### 3. HamCard Variants Enhancement (HamCard.kt)
**File:** `app/src/main/java/com/hamdars/app/ui/kit/ham/HamCard.kt`

**Current:** Basic elevated card with `surface` container color, level-1 elevation, `hamPress` on click

**Add:**
```kotlin
enum class HamCardVariant { Elevated, Outlined, Filled }
```
- `Elevated` (current default): `surface` + elevation Level1
- `Outlined`: `surface` + `StrokeWidth.Hairline` border in `outlineVariant`, no elevation
- `Filled`: `surfaceContainerHigh` background, no elevation, no border

**Preserve:** `contentPadding` parameter, `onClick` with `hamPress`, RTL semantics.

**Verification:** Preview entries for all 3 variants in both themes.

---

### 4. HamChip Domain Awareness (HamChip.kt)
**File:** `app/src/main/java/com/hamdars/app/ui/kit/ham/HamChip.kt`

**Current:** Single FilterChip variant using `primaryContainer` selected state

**Add:**
```kotlin
enum class HamChipVariant { Filter, Input, Choice, Action }
```
- **Filter** (current): `primaryContainer` selected, full pill shape
- **Input**: `surfaceContainerHigh` background, `primary` label, close icon, pill shape
- **Choice**: `tertiaryContainer` selected, checkmark leading, `outlineVariant` border when unselected
- **Action**: `primary` background, `onPrimary` label, elevated, icon leading

**Domain Awareness:** Add `domain: HamDomain` parameter
- Study → `primary`/`primaryContainer`
- Personal → `tertiary`/`tertiaryContainer`
- Work → `workPrimary`/`workPrimaryContainer`

**Preserve:** Minimum 48dp touch target, RTL semantics, `contentDescription`.

**Verification:** Preview entries for all 4 variants × 3 domains × 2 themes.

---

### 5. HamSheet — Verify Complete (HamSheet.kt)
**Status:** Already implements bottom sheet with drag handle, sticky actions, RTL, skipPartiallyExpanded. Matches spec. **No changes needed.**

---

### 6. HamSkeleton — Verify Complete (HamSkeleton.kt)
**Status:** Already implements shimmer with animator scale guard, RTL-aware. Matches spec. **No changes needed.**

---

### 7. HamMarginRule — Verify Complete (HamMargin.kt)
**Status:** Already implements margin rule with ticks, emphasized ticks, `HamTimelineRow`. Matches spec. **No changes needed.**

---

### 8. HamProgressRing — Verify Complete (HamProgressRing.kt)
**Status:** Already implements RTL fill direction, Canvas-based, Persian digits. Matches spec. **No changes needed.**

---

### 9. Add Unit Tests
**Location:** `app/src/test/java/com/hamdars/app/ui/kit/ham/`

**Tests needed:**
- `HamThemeDomainTest` — domain color resolution in light/dark
- `HamButtonVariantTest` — all 8 variants render correctly
- `HamCardVariantTest` — all 3 variants render correctly
- `HamChipDomainTest` — 4 variants × 3 domains render correctly

---

### 10. Verification Gates (Run After Each Task)
```bash
./gradlew :app:testDebugUnitTest --offline
python3 tooling/audit_strings.py
./gradlew :app:assembleDebug --offline
./gradlew :app:assembleRelease --offline
bash tooling/verify.sh
```

---

## Acceptance Criteria (from IMPLEMENTATION_PLAN.md)
- [ ] `HamGalleryScreen` renders all components in both themes, RTL, 130% font scale
- [ ] Zero `audit_strings.py` violations
- [ ] Unit tests cover token utilities and component variants
- [ ] `verify.sh` exits 0

---

## Commit Discipline
- One commit per logical step
- Update `docs/TODO.md` checkboxes as you go
- Screenshots to `test-evidence/`
- Commit message: `feat(ui): implement slice 1 design system tokens and core components`

---

## Dependencies & Constraints
- **No new dependencies** — use existing Compose/Material3 APIs only
- **RTL first** — all components tested in forced RTL (`LocalLayoutDirection provides LayoutDirection.Rtl`)
- **Font scale 130%** — no clipping, wrapping acceptable
- **Dark mode** — all tokens defined for both themes
- **JAVA_HOME** must point to `tooling/jdk-17.0.20.1+1` (AGP 8.5.2 requires Java 17)
- **AppClock grep** must be 0 before commit

---

## Risk Mitigation
| Risk | Mitigation |
|------|------------|
| Domain accents break WCAG | DOMAIN_ACCENTS.md verified — all pass AA on applicable roles |
| RTL regression on new variants | Test every variant in forced RTL before commit |
| Breaking existing call sites | All changes additive — new enum values, optional params only |

---

## Plan Ready
This plan is implementation-ready. Proceed to execute tasks 1-4 (enhancements), run verification, then commit and push.