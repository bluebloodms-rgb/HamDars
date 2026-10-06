# HamDars — SCREEN INVENTORY (Phase 0)

> Every entry below was read from the source. Nothing is invented. Counts are
> grep-derived from `app/src/main` (165 `.kt`) and `app/src/debug` (10 `.kt`).
>
> **Legend for "Implementation status":** `IMPLEMENTED` (wired to the nav graph
> and reachable) · `IMPLEMENTED (debug-only)` (guarded by `BuildConfig.DEBUG`)
> · `PARTIALLY_IMPLEMENTED` (some behaviour wired, some of the component unused)
> · `DEAD` (no production call site).
>
> **Totals: 24 navigation destinations, 5 tabs, 19 secondary routes,
> 23 dialogs/sheets/overlays, 3 debug preview activities.**

---

## A. Navigation destinations (24)

### Tab roots (5) — declared in `ui/HamdarsNavApp.kt:84-92`

| ID | Route | Name (Persian) | Purpose | Entry |
|---|---|---|---|---|
| SCREEN-001 | `today` | امروز | Daily dashboard: greeting, Jalali date, week strip, next-session hero, generate-plan buttons, deadline list, today's plan chunks, habit check-ins, vocab deck entry | App start / bottom nav |
| SCREEN-002 | `timetable` | برنامه هفتگی | Weekly class grid, Saturday→Friday, with a "now" line and overlap detection | Bottom nav / Today button / More→Guide |
| SCREEN-003 | `tasks` | تسک‌ها | Task & exam list with course/type/status filters, swipe-to-complete, AI quick-add bar | Bottom nav / Today |
| SCREEN-004 | `calendar` | تقویم | Jalali month grid with per-day dots + day agenda | Bottom nav |
| SCREEN-005 | `more` | بیشتر | Settings hub: courses, fixed blocks, habits, report, pomodoro, vocab, settings, chat, AI, web remote, backup, about, guide | Bottom nav / post-onboarding |

**Owner:** `Tab` sealed class (`HamdarsNavApp.kt:84-90`); icons `Icons.Default.{Home,EventNote,Checklist,DateRange,MoreHoriz}`; labels inline Persian.
**Shared chrome:** all five render inside one `Scaffold` whose `bottomBar` is a **raw M3 `NavigationBar`** (`HamdarsNavApp.kt:175-228`), *not* the shared `HamNavBar`.

---

### Secondary routes (19)

| ID | Route | Screen composable | VM / state owner | Data sources | Status |
|---|---|---|---|---|---|
| SCREEN-006 | `courses` | `ui/screens/courses/CoursesScreen.kt:76` | `CoursesViewModel` `:53` | `CourseDao`, `SettingsRepository` | IMPLEMENTED |
| SCREEN-007 | `course/{id}` | `ui/screens/courses/CourseDetailScreen.kt:175` | `CourseDetailViewModel` `:60` (`SavedStateHandle`) | `CourseDao`, `SessionDao`, `TaskDao`, `StudyLogDao`, `SettingsRepository`, `ReminderScheduler` | IMPLEMENTED |
| SCREEN-008 | `fixed` | `ui/screens/more/FixedBlocksScreen.kt:75` | `FixedBlocksViewModel` `:61` | `FixedBlockDao` | IMPLEMENTED |
| SCREEN-009 | `habits` | `ui/screens/more/HabitsScreen.kt:120` | `HabitsViewModel` `:60` | `HabitDao`, `ChellehDao`, `AppClock` | IMPLEMENTED (title rendered twice — BUG-023) |
| SCREEN-010 | `chelleh/wizard` | `ui/screens/chelleh/ChellehWizardScreen.kt:99` | `ChellehWizardViewModel` `:61` | `ChellehService`, `AppClock` | IMPLEMENTED |
| SCREEN-011 | `chelleh/{id}` | `ui/screens/chelleh/ChellehDetailScreen.kt:162` | `ChellehDetailViewModel` `:75` (`SavedStateHandle`) | `ChellehDao`, `ChellehService`, `AppClock` | IMPLEMENTED |
| SCREEN-012 | `report` | `ui/screens/more/WeeklyReportScreen.kt:189` | `WeeklyReportViewModel` `:58` | `StudyLogDao`, `TaskDao`, `HabitDao`, `CourseDao`, `SessionDao`, `AiAssistant`, `AiSettingsRepository` | IMPLEMENTED |
| SCREEN-013 | `backup` | `ui/screens/more/BackupScreen.kt:34` | `BackupVm` `:28` | `BackupService`, `AppClock`, `Context` | IMPLEMENTED |
| SCREEN-014 | `about` | `ui/screens/more/AboutScreen.kt:24` | **no VM** — `remember { runCatching { packageManager… } }` | `PackageManager` | IMPLEMENTED |
| SCREEN-015 | `settings` | `ui/screens/more/SettingsScreen.kt:82` (+ `SettingsScreenBody.kt:39`) | `SettingsVm` `:37` | `SettingsRepository`, `ReminderScheduler`, `VocabService`, `AppClock` | IMPLEMENTED |
| SCREEN-016 | `webremote` | `ui/screens/more/WebRemoteScreen.kt:61` | `WebRemoteVm` `:42` | `WebRemoteController` | IMPLEMENTED |
| SCREEN-017 | `ai-settings` | `ui/screens/ai/AiSettingsPage.kt:68` | `AiSettingsViewModel` `:34` (13 mutable state fields) | `AiSettingsRepository`, `AiProvider`, `ApiKeyStore`, `ProxyStore`, `ModelFetcher`, `ModelFileStore`, `ConnectionProbe`, `Context` | IMPLEMENTED |
| SCREEN-018 | `chat` | `ui/screens/chat/ChatScreen.kt:130` → `ChatContent` `:163` | `ChatViewModel` (`ai/chat/ChatViewModel.kt:48`) | `AiAgentExecutor`, `AiProvider`, `AiSafetyPolicy`, `AiSettingsRepository`, `CourseDao`, `AppClock` | PARTIALLY_IMPLEMENTED (`onNavigate` never wired — BUG-009) |
| SCREEN-019 | `pomodoro?taskId={taskId}` | `ui/screens/pomodoro/PomodoroScreen.kt:74` | `PomodoroViewModel` `:44` — **obtained inside the composable body** `:76` | `TaskDao`, `SettingsRepository`; also `PomodoroState` | IMPLEMENTED (bypasses DI — see BUG in TECH_DEBT) |
| SCREEN-020 | `guide` | `ui/onboarding/GuideScreen.kt:31` | **no VM, no state** — reads `CoachTours` | `data/onboarding/CoachTours` | IMPLEMENTED |
| SCREEN-021 | `vocab` | `ui/screens/vocab/VocabListScreen.kt:88` | `VocabListViewModel` `:56` | `VocabService` | IMPLEMENTED |
| SCREEN-022 | `vocab/deck/{deckId}` | `ui/screens/vocab/VocabDeckScreen.kt:273` | `VocabDeckViewModel` `:90` | `VocabService`, `CourseDao`, `HabitDao`, `Context` | IMPLEMENTED (5 sheets; `loading` flag unread — BUG-008) |
| SCREEN-023 | `vocab/review/{deckId}` | `ui/screens/vocab/VocabReviewScreen.kt:173` | `VocabReviewViewModel` `:58` | `VocabService`, `ChellehService` | IMPLEMENTED |
| SCREEN-024 | `design-gallery` | `ui/kit/ham/HamGallery.kt:40` | **no VM** | none (static) | IMPLEMENTED (**debug-only**, `HamdarsNavApp.kt:390`) |

---

## B. Dialogs, bottom sheets and overlays (23)

| ID | Component | File:line | Mechanism | Production call sites |
|---|---|---|---|---|
| DIALOG-001 | `FormSheet` | `ui/kit/FormKit.kt:46` | `ModalBottomSheet` | 4 (`FixedBlocksScreen:154`, `TaskFormDialog:99`, `SessionFormDialog:53`, `CourseFormDialog:52`) |
| DIALOG-002 | `HamSheet` | `ui/kit/ham/HamSheet.kt:32` | `ModalBottomSheet` | 9 (`VocabDeckScreen:704,743,794,899`, `VocabListScreen:244`, `AiSettingsList:188,353`, `ModelPickerSheet:104`) |
| DIALOG-003 | `ConfirmDialog` | `ui/screens/SharedWidgets.kt:36` | `AlertDialog` | 7 (timetable, course detail, fixed, habits ×2, vocab list, vocab deck) |
| DIALOG-004 | `ColorPickerRow` | `ui/screens/SharedWidgets.kt:77` | inline row | 1 (`CourseFormDialog:82`) |
| DIALOG-005 | `TaskFormDialog` | `ui/screens/TaskFormDialog.kt:40` | `FormSheet` + date/time pickers | 3 (`TodayScreen:1181`, `TasksScreen:345`) — 13 local states |
| DIALOG-006 | `TaskDetailDialog` | `ui/screens/tasks/TaskDetailDialog.kt:30` | `AlertDialog` (+2 nested) | 1 (`TasksScreen:329`) — reads `PomodoroState` directly |
| DIALOG-007 | `CourseFormDialog` | `ui/screens/courses/CourseFormDialog.kt:26` | `FormSheet` | 2 (`CoursesScreen:123`, `CourseDetailScreen:235`) — 10 local states |
| DIALOG-008 | `SessionFormDialog` | `ui/screens/courses/SessionFormDialog.kt:35` | `FormSheet` | 1 (`CourseDetailScreen:244`) — 7 local states |
| DIALOG-009 | `FixedBlockFormDialog` (private) | `ui/screens/more/FixedBlocksScreen.kt:146` | `FormSheet` | 1 |
| DIALOG-010 | `HabitFormDialog` (private) | `ui/screens/more/HabitsScreen.kt:290` | `AlertDialog` | 1 |
| DIALOG-011 | Habit kind picker (private) | `ui/screens/more/HabitsScreen.kt:234` | `AlertDialog` | 1 (simple vs growth) |
| DIALOG-012 | `SimpleTimePickerDialog` | `ui/screens/TimePickers.kt:35` | `Dialog` | 3 via `TimeField` — 15-minute minute granularity only |
| DIALOG-013 | `TimeField` | `ui/screens/TimePickers.kt:81` | wrapper | 3 (`FixedBlocks:187`, `SessionForm:106`, `TaskForm:159`) |
| DIALOG-014 | `JalaliDatePickerDialog` | `ui/screens/JalaliDatePickerDialog.kt:55` | `Dialog` | 3 (`TaskForm:181`, `SettingsBody:150`, `ChellehWizard:198`) — handles impossible days |
| DIALOG-015 | `ValueField` | `ui/kit/FormKit.kt:143` | `Button` (load-bearing comment `:151-153`) | 1 (`ChellehWizard:342`) |
| DIALOG-016 | `ModelPickerSheet` | `ui/screens/ai/ModelPickerSheet.kt:90` | `HamSheet` | 1 (`AiSettingsPage:124`) |
| DIALOG-017 | `ConsentDialog` | `ui/screens/ai/AiSettingsSections.kt:359` | `AlertDialog` | 1 (`AiSettingsPage:221`) |
| DIALOG-018 | `ModeSheet` | `ui/screens/ai/AiSettingsList.kt:348` | `HamSheet` (`saveLabel=null`) | 1 (`AiSettingsPage:249`) |
| DIALOG-019 | `ProxySubScreen` | `ui/screens/ai/AiSettingsList.kt:163` | `HamSheet` | 1 (`AiSettingsPage:230`) |
| DIALOG-020 | `WhatsNewSheet` | `ui/onboarding/WhatsNewSheet.kt:25` | **bare `ModalBottomSheet`** | 1 (`HamdarsNavApp:401`) |
| DIALOG-021 | `CoachMarksOverlay` | `ui/onboarding/CoachMarksOverlay.kt:42` | full-screen scrim overlay | 2 (`HamdarsNavApp:409`, `TasksScreen:370`) |
| DIALOG-022 | `WelcomeCarousel` | `ui/onboarding/WelcomeCarousel.kt:32` | `HorizontalPager` | 1 (`HamdarsNavApp:134`) — first-launch gate |
| DIALOG-023 | `AiActionConfirmation` | `ui/screens/ai/AiActionConfirmation.kt:80`, `:186` | `AlertDialog` | **0 — DEAD in production**; only `debug/AiConfirmPreviewActivity.kt:49` + a unit test |

**Also present, screen-local:** `ChunkActionsSheet` (`TodayScreen:1193`),
`TimeFieldDialog` (`:1232`, free 2-digit minutes — differs from DIALOG-012's
15-minute steps), `DurationFieldDialog` (`:1282`), `VocabDeckPickerSheet`
(`:773`), `CreateDeckSheet` (`VocabListScreen:238`), `AddCardSheet` /
`BulkAddSheet` / `EditCardSheet` / `DeckSettingsSheet` (`VocabDeckScreen:429,438,447,466`).

---

## C. Design-system kit components (16, `ui/kit/ham/`)

| Component | File:line | Production call sites | Notes |
|---|---|---|---|
| `HamButton` | `HamButton.kt:24` | 19 (5 screens) | `HamButtonVariant{Filled,Tonal,Text,Icon}`; `loading` slot |
| `HamCard` | `HamCard.kt:27` | 9 (4 screens) | wraps `hamPress` when `onClick != null` |
| `HamInput` | `HamInput.kt:18` | 13 (3 screens) | helper + error slots |
| `HamChip` | `HamChip.kt:17` | 2 | 48 dp min target |
| `HamDeadlineChip` | `HamDeadline.kt:73` | 3 | urgency ramp + icon + Persian word (never colour alone) |
| `HamProgressRing` | `HamProgressRing.kt:34` | 2 | explicit RTL `sweepAngle` mirroring (`:50,63`) |
| `HamHabitRing` | `HamHabitRing.kt:32` | 1 | 48 dp, `Role.Checkbox` |
| `HamTaskCheck` | `HamTaskCheck.kt:34` | 1 | 48 dp |
| `HamListRow` | `HamListRow.kt:23` | 2 | default trailing `‹` |
| `HamSkeleton` | `HamSkeleton.kt:29` | 5 (2 screens) | static when animator scale ≤ 0 |
| `HamEmptyState` | `HamEmptyState.kt:45` | 9 (5 direct + 4 via `EmptyState`) | 4 `Canvas` artworks (`HamEmptyArt{Courses,Tasks,Vocab,Report}`) |
| `HamPress` | `HamPress.kt:32` | 8 | `Modifier` extension; scale 0.985, no ripple, haptic gated on animator scale |
| `HamMarginRule` | `HamMargin.kt:45` | via `MarginRuleHost` (6) | the signature margin rule |
| `HamSheet` | `HamSheet.kt:32` | 9 | see DIALOG-002 |
| `HamNavBar` | `HamNavBar.kt:34` | **0 — UNUSED** | replaced by a raw `NavigationBar` at `HamdarsNavApp.kt:175`; only the debug gallery uses it |
| `HamGallery` | `HamGallery.kt:40` | debug route only | the "spec-by-example" site for the kit |

**Dead inside the kit:** `HamTimelineRow` (`HamMargin.kt:92`), `HamTileMark`
(`:126`), `HamNumeralHero` composable (`HamDeadline.kt:116` — name shadowed by
the `TextStyle` of the same name in `ui/theme/Type.kt:92`), `SmallCard`
(`ui/screens/today/TodayChrome.kt:393`), `TimelineBar`
(`ui/screens/EmptyState.kt:60`), `ProxySection`
(`ui/screens/ai/AiSettingsSections.kt:55`).

**Whole dead file:** `ui/screens/TimetableScreen.kt` (24 lines) — a Milestone-1
empty-state stub `TimetableScreen()` that the nav graph does not reference
(it imports `ui.screens.timetable.TimetableScreen`). **BUG-006.**

---

## D. Debug-only preview activities (3)

All `android:exported="true"` in `src/debug/AndroidManifest.xml:55-66`, so they
never exist in a release build.

| Activity | Renders | Purpose |
|---|---|---|
| `debug/AiConfirmPreviewActivity.kt:32` | `AiActionConfirmation` | Render the agent-confirmation dialog in the real theme before shipping (`--es variant create\|delete\|update`). **Sole host of DIALOG-023.** |
| `debug/ChatPreviewActivity.kt:36` | `ChatContent` | Render remote/local chat threads without spending tokens (`--es state remote\|local`) |
| `debug/AiProxyPreviewActivity.kt:…` | `ProxySubScreen` | Render the proxy sub-screen |

These exist because the repo has no Compose UI tests; they are the substitute.

---

## E. Empty / loading / error coverage matrix

Legend: ✅ implemented · ❌ absent · ⚠️ partial or non-fatal.

| Screen | Empty | Loading | Error |
|---|---|---|---|
| SCREEN-001 today | ✅ ×3 | ✅ `SkeletonBody` `:870` | ✅ planner `onFailure` `:383,398` |
| SCREEN-002 timetable | ✅ | ❌ | ⚠️ overlap banner is a warning |
| SCREEN-003 tasks | ✅ | ❌ | ❌ |
| SCREEN-004 calendar | ✅ | ❌ | ❌ |
| SCREEN-005 more | n/a | ❌ | ❌ |
| SCREEN-006 courses | ✅ | ❌ | ❌ |
| SCREEN-007 course/{id} | ✅ ×2 | ❌ | ❌ |
| SCREEN-008 fixed | ✅ | ❌ | ✅ in-sheet |
| SCREEN-009 habits | ✅ ×2 | ❌ | ✅ autofocus |
| SCREEN-010 chelleh/wizard | n/a | ✅ step bar | ✅ per-step |
| SCREEN-011 chelleh/{id} | ✅ | ✅ `!state.loaded` | ✅ |
| SCREEN-012 report | ✅ ×2 | ✅ | ✅ + privacy fallback |
| SCREEN-013 backup | n/a | ✅ | ✅ ×4 |
| SCREEN-014 about | n/a | n/a | ✅ `runCatching` → `—` |
| SCREEN-015 settings | n/a | ❌ | ✅ ×3 |
| SCREEN-016 webremote | ❌ | ❌ | ✅ ×4 |
| SCREEN-017 ai-settings | ✅ | ✅ ×2 | ✅ ×4 |
| SCREEN-018 chat | ❌ | ✅ `ThinkingRow` | ✅ `FailedRow` |
| SCREEN-019 pomodoro | ❌ | ❌ | ❌ |
| SCREEN-020 guide | ❌ | ❌ | ❌ |
| SCREEN-021 vocab | ✅ | ❌ | ❌ |
| SCREEN-022 vocab/deck | ✅ ×2 | ❌ (flag unread) | ⚠️ plain `Text` |
| SCREEN-023 vocab/review | ✅ ×2 | ✅ skeleton | ⚠️ plain `Text` |
| SCREEN-024 design-gallery | n/a | n/a | n/a |

**Screens with none of empty / loading / error:** SCREEN-005, 018, 019, 020.

---

## F. Verified on device (2026-10-06, SM-A546E / Android 16)

Screens actually launched and dumped via `uiautomator`, with the owner's real
data present. 0 FATAL / `AndroidRuntime` entries for the whole session.

| Screen | Result |
|---|---|
| SCREEN-001 today | ✅ renders; greeting «ظهر بخیر», «سه‌شنبه ۱۴ مهر ۱۴۰۵», week strip ش..ج with س ۱۴ selected, next-session hero «نظری · ۲۰۲ / ۱۶:۳۰ / الکترونیک ۱ / امروز!», deadline rows, 3 task rows |
| SCREEN-002 timetable | ✅ weekly grid renders real courses (سیگنال‌ها و سیستم‌ها, سیستم های تصویرگر, زبان, مدار ۱, کار, اندیشه ۲) with hour axis 06:00–16:00 |
| SCREEN-003 tasks | ✅ filters (باز/در حال انجام/تمام‌شده + 6 type chips + 7 course chips), quick-add bar with «تجزیه», real overdue tasks («۹ روز عقب افتاده») |
| SCREEN-004 calendar | ✅ Jalali month grid مهر ۱۴۰۵, day agenda for ۱۴ مهر with 4 sessions + 1 task |
| SCREEN-005 more | ✅ all sections present incl. the debug-only «گالری کامپوننت» |
| SCREEN-015 settings | ✅ «بازگشت / تنظیمات / ساعت روز» |
| SCREEN-021 vocab | ✅ «برگشت / واژگان / دسته‌ها / reading 2 / در انتظار ۱ • جدید ۴ / ۵ کارت آماده مرور» |

**BUG-002 and BUG-003 were both reproduced on device** — see `OBSERVED_BUGS.md`.
