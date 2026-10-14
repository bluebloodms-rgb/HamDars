# HamDars — INFORMATION_ARCHITECTURE.md (Phase 3 UX Gate)

> Global navigation architecture, screen hierarchy, navigation graph, and backstack specification for HamDars Life OS.

---

## 1. Global Navigation Architecture

### Navigation Shell Design

**Pattern:** 4-item Bottom Navigation Bar + Domain Switcher in Today Hub

| Index | Destination | Icon | Label | Role |
|-------|-------------|------|-------|------|
| 0 | **Today Hub** | `Icons.Default.Today` | «امروز» | Shared daily overview (all domains) |
| 1 | **Tasks** | `Icons.Default.Checklist` | «تسک‌ها» | Unified task list, domain-filterable |
| 2 | **Calendar** | `Icons.Default.CalendarMonth` | «تقویم» | Unified Jalali calendar, domain-filtered |
| 3 | **More** | `Icons.Default.MoreHoriz` | «بیشتر» | Domain hub (Study/Work/Personal) + Settings |

**Domain Switcher** — Located in Today Hub header (dropdown). Toggles the active domain context for the Tasks and Calendar tabs. Does not affect Today Hub (always shows all domains).

**Rationale:**
- 4-item bottom nav fits comfortably on mobile; avoids 5th item crowding
- Today Hub is the primary landing screen (highest frequency)
- Domain switcher in Today Hub header keeps bottom nav stable; avoids tab proliferation
- More tab serves as domain hub + settings gateway (12 destinations)

---

## 2. Screen Hierarchy & Taxonomy

```
App Root
├── Today Hub (Shared Daily Overview)                    ← Root / Home
├── Tasks (Shared, domain-filterable)
│   ├── Task List (domain-filtered: All/Study/Work/Personal)
│   ├── Task Detail
│   ├── Task Form Dialog (create/edit)
│   └── Quick-Add Bottom Sheet (NL Parse)
├── Calendar (Shared)
│   ├── Month View (Jalali grid)
│   ├── Week View (horizontal scroll)
│   ├── Day Agenda (vertical list)
│   ├── Event/Session Detail
│   └── Session Form Dialog
├── More (Domain Hub + Settings)
│   ├── Study Vertical
│   │   ├── Courses List
│   │   ├── Course Detail
│   │   ├── Exams & Assignments
│   │   ├── Vocab Deck List
│   │   │   └── Vocab Deck Detail
│   │   │       └── Vocab Review Session
│   │   ├── Study Sessions
│   │   └── AutoPlanner (Generate Daily/Weekly)
│   ├── Work Vertical
│   │   ├── Projects List
│   │   │   └── Project Detail
│   │   │       ├── Work Tasks
│   │   │       ├── Milestones
│   │   │       └── Meeting Notes
│   │   └── Meeting Notes List
│   ├── Personal Vertical
│   │   ├── Personal Tasks
│   │   ├── Private Notes (encrypted)
│   │   ├── Habits (Chelleh streaks)
│   │   └── Personal Projects (milestone goals)
│   └── Settings / Chat / AI / WebRemote / Backup / About / Guide
├── AI Chat
│   ├── Chat List
│   ├── Chat Session
│   └── AI Settings
├── Pomodoro
│   ├── Timer Screen (foreground service)
│   └── Pomodoro Settings
└── Settings
    ├── General (day start/end, notifications)
    ├── Pomodoro Durations
    ├── Chelleh Settings (grace, nudge)
    ├── Vocab (daily limits, review time)
    ├── AI Settings (mode, endpoint, key, proxy)
    └── WebRemote (toggle, port, passphrase)
```

---

## 3. Navigation Graph & Backstack Specification

### Route Definitions

| Route Pattern | Screen | Type | Parent Hub |
|---------------|--------|------|------------|
| `today` | Today Hub | Hub | — |
| `tasks` | Tasks List | Hub | — |
| `calendar` | Calendar | Hub | — |
| `more` | More Hub | Hub | — |
| `tasks?domain={domain}` | Tasks List (filtered) | Child | Tasks |
| `task/{id}` | Task Detail | Detail | Tasks |
| `task/new` | Task Form Dialog | Dialog | Tasks |
| `task/{id}/edit` | Task Form Dialog | Dialog | Task Detail |
| `calendar` | Calendar Month | Hub | — |
| `calendar/week` | Calendar Week | Child | Calendar |
| `calendar/day/{date}` | Day Agenda | Child | Calendar |
| `session/{id}` | Session Detail | Detail | Calendar |
| `more` | More Hub | Hub | — |
| `courses` | Courses List | Child | More |
| `course/{id}` | Course Detail | Detail | Courses |
| `vocab` | Vocab Deck List | Child | More |
| `vocab/deck/{id}` | Vocab Deck Detail | Detail | Vocab |
| `vocab/deck/{id}/review` | Review Session | Child | Vocab Deck |
| `projects` | Projects List | Child | More |
| `project/{id}` | Project Detail | Detail | Projects |
| `project/{id}/meeting` | Meeting Note Form | Dialog | Project Detail |
| `meeting/{id}` | Meeting Note Detail | Detail | Project Detail |
| `meeting/{id}/action-items` | Action Items | Child | Meeting Note |
| `habits` | Habits List | Child | More |
| `habit/{id}` | Habit Detail | Detail | Habits |
| `chelleh/{id}` | Chelleh Detail | Detail | Habit Detail |
| `notes` | Notes List | Child | More |
| `note/{id}` | Note Detail | Detail | Notes |
| `note/new` | Note Form Dialog | Dialog | Notes |
| `settings` | Settings | Child | More |
| `chat` | AI Chat List | Hub | — |
| `chat/{id}` | Chat Session | Child | Chat |
| `pomodoro` | Pomodoro Timer | Hub | — |
| `settings/*` | Settings Screens | Child | Settings |

---

### Navigation Actions & Backstack Rules

| Action | Navigation Command | Backstack Behavior |
|--------|-------------------|-------------------|
| **Hub → Hub** (e.g., Today → Tasks) | `navigate(route) { popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true }` | Preserves scroll/state of both hubs; allows instant return |
| **Hub → Child** (e.g., Tasks → Task Detail) | `navigate(route)` | Child pushed on top; back returns to parent hub with state restored |
| **Child → Detail** (e.g., Course List → Course Detail) | `navigate(route)` | Detail pushed; back returns to parent list with scroll restored |
| **Deep Link Entry** (e.g., `hamdars://course/123`) | `navigate(route) { popUpTo(startDestination) { inclusive = true } }` | Clears backstack to root; enters at detail; back exits app |
| **Tab Re-selection** (active tab tapped again) | `navController.popBackStack(route, inclusive = true); navigate(route)` | Clears child stack; scrolls to top; triggers refresh |
| **Tab Switch** (inactive tab tapped) | `navigate(route) { popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true }` | Preserves child state of both tabs; instant switch |
| **Dialog / Bottom Sheet** | `showDialog()` / `showBottomSheet()` | Back press dismisses; backdrop tap dismisses; no backstack entry |

---

### Bug-003 Fix: More Tab Always Returns to Hub

**Problem:** `More` tab with `popUpTo(startDestination) { saveState = true }` + `restoreState = true` restores last child instead of hub.

**Fix:** Explicit hub navigation for More tab:

```kotlin
// More tab selection
when (tab.route) {
    "more" -> navController.navigate("more") {
        popUpTo("more") { inclusive = true }  // Force pop to hub, discard children
        launchSingleTop = true
        restoreState = false  // Don't restore child state
    }
    else -> standardTabSwitch(tab.route)
}
```

**Rationale:** `inclusive = true` pops the `more` destination itself, forcing fresh hub creation. `restoreState = false` prevents child restoration.

---

### Bug-004 Fix: Tab Selection on Child Routes

**Problem:** `val selected = currentRoute == tab.route` — exact match fails on child routes.

**Fix:** Prefix match on route hierarchy:

```kotlin
val selected = currentRoute.startsWith(tab.route)
```

| Current Route | Tab Route | `startsWith` Match | Selected |
|---------------|-----------|-------------------|----------|
| `settings` | `more` | `settings`.startsWith(`more`) = false | ✅ More tab selected |
| `course/42` | `more` | false | ✅ |
| `vocab/deck/5` | `more` | false | ✅ |
| `tasks` | `tasks` | true | ✅ |
| `task/42` | `tasks` | true | ✅ |

---

### Deep Link & Intent Contract

| Deep Link | Target Screen | Behavior |
|-----------|---------------|----------|
| `hamdars://course/{id}` | Course Detail | Enters at detail; back exits to Courses List |
| `hamdars://project/{id}` | Project Detail | Enters at detail; back → Projects List |
| `hamdars://vocab/deck/{id}` | Vocab Deck Detail | Enters at detail; back → Vocab List |
| `hamdars://task/{id}` | Task Detail | Enters at detail; back → Tasks List (domain=ALL) |
| `hamdars://chat` | AI Chat List | Enters Chat Hub |
| `hamdars://pomodoro` | Pomodoro Timer | Enters Pomodoro Hub |

---

## 4. Deep Link & Intent Contract

| Deep Link Pattern | Target Screen | Backstack Behavior |
|-------------------|---------------|-------------------|
| `hamdars://course/{id}` | Course Detail | Enters at detail; back exits to Courses List (not app) |
| `hamdars://project/{id}` | Project Detail | Enters at detail; back → Projects List |
| `hamdars://vocab/deck/{id}` | Vocab Deck Detail | Enters at detail; back → Vocab List |
| `hamdars://task/{id}` | Task Detail | Enters at detail; back → Tasks List (domain=ALL) |
| `hamdars://chat` | AI Chat List | Enters Chat Hub |
| `hamdars://pomodoro` | Pomodoro Timer | Enters Pomodoro Hub |

**Implementation:** `NavDeepLinkBuilder` with `setComponentName` + `setGraph`; `NavDeepLink` in `NavHost` graph.

---

## 5. Domain Switcher Behavior

**Location:** Today Hub header (dropdown menu)

**States:**
- **All** (default) — Shows all domains in Tasks/Calendar
- **Study** — Filters Tasks & Calendar to `domain = STUDY`
- **Work** — Filters Tasks & Calendar to `domain = WORK`
- **Personal** — Filters Tasks & Calendar to `domain = PERSONAL`

**Behavior:**
- Persisted in `SettingsRepository` (survives app restart)
- Affects Tasks tab filter + Calendar domain filter
- Today Hub always shows ALL domains (unified view)
- Persisted per-user; no cloud sync

---

## 6. State Preservation Matrix

| Screen Type | State Preserved | Mechanism |
|-------------|----------------|-----------|
| Hub (Today, Tasks, Calendar, More) | Scroll position, filter state, scroll offset | `saveState = true` + `restoreState = true` on tab switch |
| List (Tasks, Courses, Projects, Vocab) | Scroll position, filter, search query | `saveState = true` on parent hub switch |
| Detail (Task, Course, Project, Note) | Form data, scroll position | ViewModel + `SavedStateHandle` |
| Form Dialog | Partial input | `SavedStateHandle` + `rememberSaveable` |
| Dialog / Bottom Sheet | Input data | `rememberSaveable` in dialog state |

---

## 6. Accessibility Navigation Order (RTL)

| Screen | TalkBack Traversal Order (RTL) |
|--------|-------------------------------|
| Today Hub | Header (Domain Switcher) → Greeting → Habit Rings → Task List (top→bottom) → Bottom Nav |
| Tasks List | Header (Filter Chips) → FAB → Task List (top→bottom) → Bottom Nav |
| Task Detail | Header (Back) → Title → Fields (top→bottom) → Actions (bottom) |
| Calendar Month | Header (Month/Year) → Grid (top-left → bottom-right RTL) → Bottom Nav |
| Meeting Note | Header (Back) → Title → Metadata → Markdown Body → Action Items → Bottom Nav |

---

*Generated as part of Phase 3 UX Gate per AI_HANDOFF.md §8*