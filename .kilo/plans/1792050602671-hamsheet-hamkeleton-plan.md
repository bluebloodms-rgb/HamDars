# Plan: Phase 6 Slice 2 — Navigation Shell & Today Hub

## Objective
Implement Slice 2 per `docs/05-tech/IMPLEMENTATION_PLAN.md` §28-55 and `docs/03-ux/INFORMATION_ARCHITECTURE.md`. Two deliverables:
1. Navigation Shell with 4-item bottom navigation resolving BUG-003 (child route trapping) and BUG-004 (tab selection highlight).
2. Redesigned Today Hub screen with domain switcher, quick action bar, habit/chellah card, loading skeletons, and empty states.

## Current State Assessment

### Navigation Shell (`ui/navigation/` or `HamdarsNavApp.kt`)
- **Status:** Exists with 5-tab bottom navigation using Material3 `NavigationBar`
- **Bugs:**
  - **BUG-003 (Child Route Trapping):** Navigation pattern already uses `popUpTo(navController.graph.startDestinationId) { saveState = true }` correctly, but Timetable tab must be removed (reducing from 5 to 4 tabs) to resolve the stranded-child issue where deeply nested subtrees aren't popped cleanly.
  - **BUG-004 (Tab Selection Highlight):** Selection logic `currentRoute == tab.route` doesn't handle hierarchy/prefix matching. Must evaluate `currentDestination?.hierarchy?.any { it.route == screen.route }` so entering detail screens under a tab maintains that tab's active highlighted indicator.
- **4 Destinations (required):** Today (`Route.Today` - start), Tasks, Calendar, More

### Today Hub (`ui/screens/today/`)
- **Status:** Already feature-rich with merged timeline, deadlines, habits, growth, vocab, planner, etc.
- **Scope additions for Slice 2:**
  1. **Header:** Jalali date with Persian numerals, domain switcher chips (All, Study, Work, Personal) using `HamChip` from Slice 1 per UXD-001.
  2. **Quick Action Bar:** Prominent button labeled **«چیدن برنامه هفته»** (BUG-002 / PD-004) using `HamButton` — navigates to daily plan generation.
  3. **Today's Overview:** Filtered list of today's schedule/tasks, reacting to the active Domain Switcher chip.
  4. **Habit/Chelleh Card:** Daily consistency check-in card using `HamCard`. Read-only on launch (respecting BUG-005/TD-003).
  5. **Loading States:** `HamSkeletonCard` and `HamSkeletonLine` during initial data fetch / first frame.
  6. **Empty States:** Friendly empty state with icon and action button when no items exist for selected domain.
  7. **FAB/Quick Add:** Direct entry point for Fast Capture (Flow 2).

## Design Tokens & References
- **Domain Switcher chips:** `HamChip` with `HamChipVariant.Action` + `domain: HamDomain` — labels: All, Study, Work, Personal
- **Quick action button:** `HamButton` (Primary) — label "چیدن_program_week" 
- **Habit card:** `HamCard` with internal skeleton lines
- **Loading skeletons:** `HamSkeletonCard` (80dp height), `HamSkeletonLine` (16dp height)
- **Empty state:** Icon + text + action button pattern from existing screens
- **RTL:** App-wide forced RTL via `HamdarsTheme` — no additional handling needed

## Invariants & Constraints
- Do NOT alter database schemas or execute Room migrations (Slice 3 territory)
- Bind Today Hub to existing baseline data/services where applicable
- All user-facing Persian strings must be defined in `res/values/strings.xml`
- Touch targets ≥ 48dp minimum (verified with fontScale 130% sweep)
- RTL layout must be preserved (app-wide forced)
- No new dependencies — use existing Compose/Material3 APIs only

## Verification & Commit
1. Run `./gradlew :app:assembleDebug --offline`
2. Run `./gradlew :app:assembleRelease --offline`
3. Run `./gradlew :app:testDebugUnitTest --offline` (all 637+ tests must pass)
4. Run `bash tooling/verify.sh` (ensure `audit_strings.py` and AppClock checks pass)
5. Update `FEEDBACK_LOG.md` (record `FEEDBACK-006: Slice 2 Navigation Shell & Today Hub`)
6. Commit with message: `feat(ui): implement slice 2 navigation shell and today hub screen`

## Expected Output Report
1. List of created or modified source files.
2. Explanation of BUG-003 and BUG-004 fix implementation in the navigation bar.
3. Full verification results from `verify.sh` and build checks.
4. Git commit SHA (`git rev-parse HEAD`) and working tree status.