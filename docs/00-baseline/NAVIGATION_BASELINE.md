# HamDars — NAVIGATION BASELINE (Phase 0)

> No navigation was changed. This document traces the graph that exists.

Owner: **`ui/HamdarsNavApp.kt`** — the single `rememberNavController()`, the
single `NavHost`, and the bottom bar, all in one 454-line file.

---

## 1. Shape of the graph

```
MainActivity (single activity, no launchMode, no configChanges)
  └─ setContent { HamdarsTheme { HamdarsNavApp() } }
       └─ GateViewModel  ── LaunchGateDecider.decide(store, dbHasData)
            ├─ LaunchGate.CAROUSEL  → WelcomeCarousel, then navigate("courses")
            └─ LaunchGate.NONE      → Scaffold
                 ├─ bottomBar = raw M3 NavigationBar  (ALWAYS VISIBLE)
                 └─ NavHost(startDestination = "today")
                      24 destinations, ONE flat graph — NO nested navigation
                      shared-axis enter/exit/pop transitions (200 ms, RTL-aware)
```

**There is exactly one `NavHost` and no nested `NavHost`, no bottom-sheet
navigation, no `dialog()` destinations, and no type-safe route API.**
All 24 destinations are siblings in one flat graph.

---

## 2. Top-level destinations (5 tabs)

`sealed class Tab` at `HamdarsNavApp.kt:84-90`; list at `:92`.

| Tab | Route | Label | Icon | RTL position (verified on device) |
|---|---|---|---|---|
| `Tab.Today` | `today` | امروز | `Icons.Default.Home` | rightmost (x≈955) |
| `Tab.Timetable` | `timetable` | برنامه هفتگی | `Icons.Default.EventNote` | x≈747 |
| `Tab.Tasks` | `tasks` | تسک‌ها | `Icons.Default.Checklist` | x≈539 |
| `Tab.Calendar` | `calendar` | تقویم | `Icons.Default.DateRange` | x≈332 |
| `Tab.More` | `more` | بیشتر | `Icons.Default.MoreHoriz` | leftmost (x≈125) |

Tab switching (`HamdarsNavApp.kt:191-195`):

```kotlin
navController.navigate(tab.route) {
    popUpTo(navController.graph.startDestinationId) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
```

Tab selection is `selected = currentRoute == tab.route` (`:187`) — an **exact
route string match**, which is the direct cause of BUG-004.

The bottom bar is a **raw `NavigationBar`**, not the shared `HamNavBar`
(deliberate, documented at `:171-173`: it carries an icon-bounce animation
`HamNavBar` has no slot for). The colours are **copy-pasted** to match the kit
(`:219-225`), which is exactly the drift risk that duplication creates.
`HamNavBar` has **zero** production call sites.

---

## 3. Complete destination table (24)

| # | Route | Arguments | Composable | Reached from | Back behaviour |
|---|---|---|---|---|---|
| 1 | `today` | — | `TodayScreen` | start destination; tabs | system back exits |
| 2 | `timetable` | — | `timetable.TimetableScreen` | tab; Today «برنامه هفتگی» button | tab |
| 3 | `tasks` | — | `TasksScreen` | tab; Today | tab |
| 4 | `calendar` | — | `CalendarScreen` | tab | tab |
| 5 | `more` | — | `MoreScreen(navController, onOpenGuide)` | tab; post-carousel (no — carousel goes to `courses`) | tab; **BUG-003** |
| 6 | `courses` | — | `CoursesScreen` | More «درس‌ها و کلاس‌ها»; **onboarding carousel finish** (`HamdarsNavApp:139`) | `popBackStack()` |
| 7 | `course/{id}` | `id` — **implicit String**, parsed with `toLatinDigits().toLongOrNull()` | `CourseDetailScreen` | Timetable, Calendar, Courses | `onBack` param → `popBackStack()` |
| 8 | `fixed` | — | `FixedBlocksScreen` | More | `popBackStack()` |
| 9 | `habits` | — | `HabitsScreen` | More | `popBackStack()` |
| 10 | `chelleh/wizard` | — | `ChellehWizardScreen` | Habits «+ افزودن» | `popBackStack()` |
| 11 | `chelleh/{id}` | `id` — `NavType.LongType` | `ChellehDetailScreen` | Today, Habits | `popBackStack()` |
| 12 | `report` | — | `WeeklyReportScreen` | More | `popBackStack()` |
| 13 | `backup` | — | `BackupScreen` | More | `popBackStack()` |
| 14 | `about` | — | `AboutScreen` | More | `popBackStack()` |
| 15 | `settings` | — | `SettingsScreen` | More | `popBackStack()` |
| 16 | `webremote` | — | `WebRemoteScreen` | More | `popBackStack()` |
| 17 | `ai-settings` | — | `AiSettingsScreen` | More; Chat «تنظیمات» | `popBackStack()` |
| 18 | `chat` | — | `ChatScreen` | More | `popBackStack()` (explicit, before navigating to `ai-settings`) |
| 19 | `pomodoro?taskId={taskId}` | `taskId` `Long`, **default `-1L`** | `PomodoroScreen` | More «پومودورو»; Tasks detail «پومودورو» | `popBackStack()` |
| 20 | `guide` | — | `GuideScreen` | More «راهنما» | `popBackStack()` |
| 21 | `vocab` | — | `VocabListScreen` | More «واژگان» | `popBackStack()` |
| 22 | `vocab/deck/{deckId}` | `deckId` `NavType.LongType` | `VocabDeckScreen` | Vocab list | `popBackStack()` |
| 23 | `vocab/review/{deckId}` | `deckId` `NavType.LongType` | `VocabReviewScreen` | Vocab list, Vocab deck, **Today deck picker** (`:269`) | `popBackStack()` |
| 24 | `design-gallery` | — | `HamGalleryScreen` | More (debug row) | `popBackStack()` — **`if (BuildConfig.DEBUG)` guard at `:390`** |

### Argument handling — three different conventions in one graph

| Convention | Destinations |
|---|---|
| `navArgument` with `NavType.LongType` | `chelleh/{id}`, `vocab/deck/{deckId}`, `vocab/review/{deckId}` |
| `navArgument` with a default | `pomodoro?taskId={taskId}` (`defaultValue = -1L`) |
| **no `navArgument` at all** | `course/{id}` — read from `SavedStateHandle` as a **String** and hand-parsed: `savedStateHandle.get<String>("id")?.toLatinDigits()?.toLongOrNull() ?: 0L` (`CourseDetailScreen.kt:71`). A malformed id silently renders the «این درس پیدا نشد» empty state rather than failing loudly. |

### Deep links

**None.** There is no `deepLink` in any `comable`, no `<intent-filter>` other
than `MAIN`/`LAUNCHER`, and no `navDeepLink`. There is also **no external entry
point of any kind** — nothing can open the app into a specific state.

### Navigation-related state that lives *outside* the graph

| State | Where | Risk |
|---|---|---|
| Onboarding gate + carousel/coach state | `remember` inside `HamdarsNavApp` (`:106-108`) | lost on configuration change; the gate is re-decided from `OnboardingStore`, which is `commit()`-persisted, so a **process death** is survivable but a **rotation** re-runs the decision |
| `ChatScreen.onNavigate` effect | `LaunchedEffect(editRequest)` → `onNavigate(...)` | the nav graph **never passes** this parameter, so the AI «ویرایش» prefill is silently dropped — **BUG-009** |
| `VocabDeckViewModel.deckId` | a private `var` on the VM (`VocabDeckScreen.kt:114`) | set from a composable parameter; not in `SavedStateHandle`, so a configuration change before `load()` completes can leave the VM pointing at deck 0 |

---

## 4. Back behaviour (verified on device)

| From | System Back | Result |
|---|---|---|
| `today` | system back | **exits the app** (verified: launcher came forward) |
| a secondary tab (timetable/tasks/calendar/more) | system back | goes to **`today`** (verified) — because tab switching pops to the start destination |
| a non-tab route | system back | returns to the previous entry (verified: Settings → back → More) |
| `settings` (from More) | system back | More ✅ — **the only way back to More once BUG-003 has been triggered** |

**There is no `BackHandler` anywhere in the app.** Every screen relies on the
default. Consequently:
- No screen can intercept Back to confirm an in-progress destructive action.
- No screen can implement "are you sure you want to discard this form".
- `TaskDetailDialog` guards a *running pomodoro* before navigating away, but
  that is a dialog-level check, not a `BackHandler`.

---

## 5. State restoration

| Scenario | Behaviour | Evidence |
|---|---|---|
| Configuration change (rotation, font scale, dark mode) | NavHost state is saved by `navigation-compose`. **Form input is lost** — 5 forms hold 7–13 fields each in `remember`. | `TaskFormDialog.kt:55-97`, `CourseFormDialog.kt:32-50`, `SessionFormDialog.kt:43-51`, `ChellehWizardScreen.kt:104-116`, `AiSettingsViewModel.kt:95-161` |
| Process death | NavHost state restored; **`SavedStateHandle` used by only 2 ViewModels** — `CourseDetailViewModel` and `ChellehDetailViewModel` — and **only to read the nav argument**. No form state is saved. | `CourseDetailScreen.kt:61`, `ChellehDetailScreen.kt:76` |
| Dark-mode switch | Theme is resolved at composition from `isSystemInDarkTheme()`; there is **no in-app theme setting** (only a debug-build override via `SET_THEME`). A system theme change recreates the activity → form state loss again. | `ui/theme/Theme.kt:130-165` |
| Font-scale change | Activity recreates → form state loss again | — |
| Pomodoro across process death | **Deliberately handled.** `MainActivity.onCreate` calls `PomodoroState.restore(this)` and re-arms the FGS only if the phase has not already expired (`MainActivity.kt:36-43`). | documented as §4.5 |

---

## 6. Transitions & RTL

`NavHost` uses shared-axis horizontal transitions at 200 ms with M3 easing, and
the direction sign is flipped for RTL (`HamdarsNavApp.kt:147-153, 238-249`):

```kotlin
val fwd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
```

So **forward slides from the reading-start side**, which in RTL is the physical
right. This is correct and verified by eye against the mockup per the
2026‑09‑27 RTL lesson.

The bottom bar additionally scales its icon to 1.15× on selection with a spring
(`:199-213`). There is **no reduced-motion handling for this bounce** — it is
the one animation in the app that ignores `Motion.systemAnimatorScale()`, which
every other component respects (e.g. `HamPress.kt:41`,
`HamSkeleton.kt:35-43`, `HamEmptyState.kt:60-76`).

---

## 7. Observed navigation defects

### BUG-003 (HIGH) — the More tab does not go to the More hub

**Reproduced deterministically on device, 2026-10-06, SM-A546E / Android 16.**

- **Expected:** tapping «بیشتر» shows the More hub (as it does on a cold start).
- **Actual:** after any More sub-page has been opened, tapping «بیشتر»
  re-opens **that last sub-page**. Verified with two different children:
  - after `vocab` → More tab lands on **Vocab list**
  - after `settings` → More tab lands on **Settings**
  Tapping it repeatedly never reaches More. It behaves the same from all five
  tab roots.
- **Reproduction:**
  1. More → «واژگان» (Vocab list)
  2. Tap any bottom-nav tab (e.g. «تقویم»)
  3. Tap «بیشتر»
  4. → Vocab list again, **not** the More hub
- **Consequence:** the More hub — the gateway to 12 further destinations
  (`courses`, `fixed`, `habits`, `report`, `pomodoro`, `vocab`, `settings`,
  `chat`, `ai-settings`, `webremote`, `backup`, `about`, `guide`) — cannot be
  reached from the primary navigation affordance. Only the system Back button
  returns to it.
- **Evidence:** the 5×3 tap matrix recorded in `OBSERVED_BUGS.md`; the other
  four tabs navigate correctly from every origin, so this is specific to the
  More entry.
- **Likely root cause (partially supported):** the tab-switch block at
  `HamdarsNavApp.kt:191-195` uses `popUpTo(startDestinationId) { saveState = true }`
  together with `restoreState = true`. The saved state for the popped `more`
  entry captures the **whole subtree** that was above it at save time, so
  restoring it re-enters the last-opened child rather than `more` itself. The
  symptom is proven; the precise `NavController` internal mechanism is
  **inferred and NOT proven** — it needs an instrumented reproduction in
  Phase 1 (see BASELINE.md Unknowns #8).

### BUG-004 (MEDIUM) — no tab renders as selected on a secondary route

`selected = currentRoute == tab.route` (`HamdarsNavApp.kt:187`) is an exact
string match against the five tab routes. On `settings`, `vocab`, `course/3`,
`pomodoro?taskId=5`, `chat`, … **no tab is highlighted at all**, while the
bottom bar remains fully visible and tappable. Verified on device (Settings
screen shows the bar with no selected item).

### BUG-002 (MEDIUM) — the label «برنامه هفتگی» denotes two different things on one screen

Verified on device by `uiautomator` bounds:

| Node | Bounds | Centre | Meaning |
|---|---|---|---|
| `برنامه هفتگی` | `[206,1185][384,1238]` | (295, 1211) | the **planner button** on the Today screen — *run the weekly planner* |
| `برنامه هفتگی` | `[666,2192][828,2242]` | (747, 2217) | the **timetable tab** in the bottom navigation |

Same words, two unrelated actions, on the same screen. This is what made
BUG-001 easy to trigger accidentally during this phase's smoke test, and it
would do the same to a user.

### Other navigation observations (not filed as separate bugs)

- **The bottom bar is visible on every one of the 24 destinations**, including
  full-screen detail and editor routes (`chelleh/wizard`, `vocab/review/…`).
  The `Scaffold` wraps the whole `NavHost`, so there is no per-route control over
  its visibility. Screens compensate with their own in-screen back button
  (`RouteTopBar`, `RouteBackButton`), so there are effectively **two** back
  affordances on those routes.
- **`course/{id}` has no `navArgument`**, so it is the one destination whose
  argument is hand-parsed from a String (see §3).
- `design-gallery` is the only route guarded by `BuildConfig.DEBUG` (`:390`),
  while `HamGalleryScreen` is also reachable via a More row guarded the same way
  (`MoreScreen.kt:88`). Two guards, one screen.
- `chat` navigates to `ai-settings` by calling `popBackStack()` and then
  `navigate()` (`:338-339`) rather than a single `navigate() { popUpTo() }` —
  it therefore leaves `chat` on the back stack in a slightly surprising order.
- Nothing prevents a **destination from being reachable only by accident**: the
  `courses` list is reachable from the onboarding carousel's «finish» action
  (`HamdarsNavApp.kt:139`) as well as from More, which means the very first
  post-onboarding screen a new user sees is the course list, not Today.
