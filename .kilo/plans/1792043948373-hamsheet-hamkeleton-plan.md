# Plan: Implement HamSheet and HamSkeleton for Phase 6 Slice 1

## Objective
Complete Phase 6 Slice 1 by implementing the two mandatory foundation components: `HamSheet` and `HamSkeleton`, as specified in the task contract and `docs/05-tech/IMPLEMENTATION_PLAN.md` §28-55. These components were verified to exist but do not fully match the detailed specifications — they need enhancement to meet the design system requirements.

## Current State Assessment

### HamSheet.kt (app/src/main/java/com/hamdars/app/ui/kit/ham/HamSheet.kt)
- **Status:** Exists as ModalBottomSheet wrapper with basic functionality
- **Gaps vs spec:**
  - ❌ Drag handle matching design tokens (no explicit drag handle; relies on ModalBottomSheet default)
  - ❌ Surface color mapped to `surfaceContainerLow` / `surfaceContainer` per DESIGN_SYSTEM.md
  - ❌ Proper window insets / IME padding handling for keyboards
  - ✓ Sheet state management (`rememberModalBottomSheetState(skipPartiallyExpanded = true)`)
  - ✓ Dismiss callback (`onDismissRequest`)
  - ✓ Sticky bottom actions (save/dismiss buttons)
  - ✓ RTL-aware (app-wide forced RTL)

### HamSkeleton.kt (app/src/main/java/com/hamdars/app/ui/kit/ham/HamSkeleton.kt)
- **Status:** Exists with alpha-pulse shimmer effect
- **Gaps vs spec:**
  - ❌ Shimmer uses alpha pulse, not gradient brush moving linearly
  - ❌ Base/highlight colors use `surfaceVariant`, not `surfaceContainer` / `surfaceContainerHigh`
  - ❌ Missing `shape: RoundedCornerShape(8.dp)` parameter (hardcoded)
  - ❌ Missing helper composables `HamSkeletonLine` and `HamSkeletonCard`

## Implementation Plan

### 1. Enhance HamSheet.kt
**File:** `app/src/main/java/com/hamdars/app/ui/kit/ham/HamSheet.kt`

**Changes:**
- Add explicit sheet background using `MaterialTheme.colorScheme.surfaceContainerLow` (partially expanded) / `surfaceContainer` (expanded)
- Add explicit drag handle at top of sheet: a 28dp high translucent bar with rounded top corners (radius `HamShapes.Sheet`), matching DESIGN_SPEC §14.5
- Add window insets/IME padding via `padding(InsetsPadding.all)` or `windowInsetsPadding` to handle keyboard when text fields are present
- Keep existing `rememberModalBottomSheetState(skipPartiallyExpanded = true)` and `onDismissRequest`
- Keep existing sticky save/dismiss button layout
- Keep existing RTL awareness (app-wide forced RTL makes this automatic)

**Design tokens to reference:**
- `HamShapes.Sheet = 28.dp` (from DesignTokens.kt)
- `MaterialTheme.colorScheme.surfaceContainer` / `surfaceContainerLow`

### 2. Enhance HamSkeleton.kt
**File:** `app/src/main/java/com/hamdars/app/ui/kit/ham/HamSkeleton.kt`

**Changes:**
- Rewrite shimmer effect to use a **gradient brush** moving linearly across the component (using `Brush` with `verticalGradient` or `linearGradient` that animates its `start` offset via `rememberInfiniteTransition`)
- Change base color to `MaterialTheme.colorScheme.surfaceContainer`, highlight color to `MaterialTheme.colorScheme.surfaceContainerHigh`
- Add `shape: RoundedCornerShape = RoundedCornerShape(8.dp)` parameter to `HamSkeleton`
- Add `HamSkeletonLine(modifier: Modifier = Modifier, width: Dp? = null, height: Dp = 16.dp)` helper composable
- Add `HamSkeletonCard(modifier: Modifier = Modifier, height: Dp = 80.dp)` helper composable

**Gradient shimmer approach:**
- Use `rememberInfiniteTransition` to animate a `fraction` value from -1f to 1f
- Apply a ` Brush.verticalGradient(colors = ...)` with fractional offset animation
- The gradient transitions between transparent and the surface colors

### 3. Add Helper Composables (HamSkeleton.kt)
- `HamSkeletonLine`: draws a single shimmering line with configurable width (use intrinsic width if null) and fixed height 16dp
- `HamSkeletonCard`: wraps content in a shimmering card with configurable height 80dp

### 4. Add Unit Tests
**File:** `app/src/test/java/com/hamdars/app/ui/kit/ham/HamSheetTest.kt` and `HamSkeletonTest.kt`

**HamSheetTest:**
- Preview test verifying sheet expands/collapses correctly
- Test `onDismissRequest` callback fires
- Test with `saveLabel = null` (single action mode)
- RTL preview verification

**HamSkeletonTest:**
- Test that default `surfaceVariant` fallback works when animator scale ≤ 0
- Test `HamSkeletonLine` renders with correct dimensions
- Test `HamSkeletonCard` renders with correct height
- Preview entries for light/dark themes
- Preview entries in forced RTL

### 5. Update FEEDBACK_LOG.md
**File:** `/home/mohammad/Desktop/HamDars/FEEDBACK_LOG.md`

**Entry to add:**
```
## FEEDBACK-005 — Phase 6 Slice 1 Foundation & Design System

**Date:** 2026-10-15  
**Phase:** 6 — Slice 1 Foundation & Design System  
**Status:** IN_PROGRESS  

### Findings

| # | Area | Finding | Severity |
|---|------|---------|----------|
| 1 | HamSheet | Drag handle, surface color mapping, IME padding incomplete per spec | HIGH |
| 2 | HamSkeleton | Shimmer uses alpha pulse instead of gradient brush; colors use surfaceVariant instead of surfaceContainer/surfaceContainerHigh; missing helper composables | HIGH |

### Resolved Owner Questions
- None

### Status

IN_PROGRESS — HamSheet and HamSkeleton enhancements in progress. Mark RESOLVED once components match specifications and verify.sh exits 0.

---
```

## Verification & Commit

1. **Run `./gradlew :app:assembleDebug --offline`** — ensure debug APK builds
2. **Run `bash tooling/verify.sh`** — must exit 0
3. **Run `./gradlew :app:testDebugUnitTest --offline`** — unit tests green
4. **Run `python3 tooling/audit_strings.py`** — exit 0 (no Persian/Arabic violations)
5. **Commit with message:** `feat(ui): implement HamSheet and HamSkeleton completing slice 1`
6. **Report:**
   - Git commit SHA (`git rev-parse HEAD`)
   - List of newly created/modified files
   - Test results from verify.sh

## Dependencies & Constraints
- **No new dependencies** — use existing Compose/Material3 APIs only (`Brush`, `rememberInfiniteTransition`, `windowInsetsPadding`, `RoundedCornerShape`)
- **RTL first** — all components tested in forced RTL (`LocalLayoutDirection provides LayoutDirection.Rtl`)
- **Font scale 130%** — no clipping, wrapping acceptable
- **Dark mode** — all tokens defined for both themes
- **JAVA_HOME** must point to `tooling/jdk-17.0.20.1+1` (AGP 8.5.2 requires Java 17)
- **AppClock grep** must be 0 before commit

## Risk Mitigation
| Risk | Mitigation |
|------|------------|
| Gradient shimmer not visible on all devices | Use `Brush` gradient with low-opacity stops; fall back to alpha pulse when animator scale ≤ 0 (same as current behavior) |
| Drag handle layout breakage in RTL | App-wide forced RTL ensures drag handle always on physical right (start edge) — verify in preview |
| IME padding conflicts with existing layouts | Use `windowInsetsPadding` only inside sheet content; top-level sheet uses fixed padding |
| Domain accent contrast on sheet surface | WCAG verified per DOMAIN_ACCENTS.md — workPrimary passes AA on surfaceContainer roles |

## Plan Ready
This plan is implementation-ready. Proceed to execute tasks.