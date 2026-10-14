# HamDars — USER_FLOWS.md (Phase 3 UX Gate)

> Step-by-step user journeys with entry, trigger, interaction, feedback, and exit states for the five core flows.

---

## Flow 1: Daily Planning & Morning Briefing

**Persona:** All (Working Student, Researcher, Transitioning Graduate)
**Frequency:** Daily (morning)
**Entry Point:** App launch → Today Hub

### Flow Steps

| Step | User Action | System Response | UI State | Feedback |
|------|-------------|----------------|----------|----------|
| 1 | App launch (cold start) | App initializes; Today Hub loads | **Loading**: `HamSkeleton` for Habit Rings, Task List, Calendar events | Skeleton shimmer matching content shape |
| 2 | Data loads | Today Hub renders | **Loaded**: Greeting + Habit Rings (Chelleh) + Task List (cross-domain) + Calendar events + AI Daily Briefing | Smooth fade-in; no jank |
| 3 | User scans Habit Rings | Visual feedback: progress arc, streak count | **Interactive**: Rings show progress, streak, tap target | Ripple on tap |
| 3a | Tap Habit Ring | Opens Habit Check-in Bottom Sheet | **Bottom Sheet**: Habit name, streak, bite options (Small/Emergency/Special), Check button | Sheet slides up; haptic light |
| 3b | Tap Check → Confirm | Habit checked; streak updated | **Success Toast**: «عادت ثبت شد · روز ۱۲» | Toast + haptic success; ring updates |
| 4 | User scans Task List | Cross-domain tasks visible (Study/Work/Personal badges) | **Loaded**: Grouped by domain, sorted by priority/due | Smooth scroll |
| 4a | Tap Task → Detail | Opens Task Detail Dialog | **Dialog**: Title, due, priority, estimate, notes, actions | Dialog slides up |
| 4b | Tap Complete → Confirm | Task marked done | **Success Toast**: «تسک انجام شد» | Haptic success; list updates |
| 5 | User taps «چیدن برنامه هفته» | AutoPlanner runs (local) | **Loading**: Spinner in button → «در حال چیدن...» | Spinner in button; disabled during |
| 5a | Plan generated | Success toast with stats | **Success Toast**: «برنامه هفته چیده شد · ۷ بلاک · ۲ در خطر» | Toast + haptic; Today Hub refreshes |
| 6 | User reviews AI Daily Briefing | AI Organizer generates digest | **Loaded**: «امروز ۷ تسک، ۳ جلسه، ۲ عادت — تمرکز روی پروژه CVPR» | Text appears in briefing card |
| 6a | Tap Briefing → AI Chat | Opens AI Chat with context | Navigate to Chat Screen | Slide transition |
| 7 | User exits app | App backgrounded | State preserved | No feedback needed |

### State Summary

| State | Visual | Duration |
|-------|--------|----------|
| **Loading** | `HamSkeleton` matching content shape | ≤ 500ms |
| **Loaded** | Full content, interactive | Until interaction |
| **Interacting** | Ripple, ripple on checkboxes, dialog slide | Immediate |
| **Success** | Green toast + haptic | 2s auto-dismiss |
| **Error** | Red banner + retry action | Until dismissed |

---

## Flow 2: Fast Capture & Intent Routing

**Persona:** All (especially Working Student, Transitioning Graduate)
**Frequency:** Multiple times/day
**Entry Point:** FAB on Tasks/Today Hub / Quick-Add shortcut

### Flow Steps

| Step | User Action | System Response | UI State | Feedback |
|------|-------------|----------------|----------|----------|
| 1 | Tap FAB «➕» / Quick-Add | Quick-Add Bottom Sheet opens | **Bottom Sheet**: Text field (focused), NL parse hint | Sheet slides up; keyboard opens; haptic light |
| 2 | Types Persian text | Real-time NL parse preview (debounced 300ms) | **Inline Preview**: Parsed intent chips (type, due, priority, course) | Chips appear below input |
| 2a | Parser confidence low | Shows ambiguity warning | **Warning Chip**: «آیا منظور «فردا» ۲۰ اسفند است؟» | Amber chip |
| 3 | User reviews parsed intent | Intent preview shows: Title, Type, Due, Priority, Course, Estimate | **Preview Card**: Editable chips for each field | Chips editable on tap |
| 3a | Edit field | Tap chip → Inline edit → Confirm | Inline edit mode | Keyboard adapts |
| 4 | Tap «ذخیره» / «تایید» | Task created via TaskService | **Success Toast**: «تسک ثبت شد · اولویت بالا · فردا ۱۴:۳۰» | Green toast + haptic; sheet dismisses |
| 4a | Parser fails | Error banner | **Error Banner**: «نمی‌توان متن را تجزیه کرد — لطفاً صریح‌تر بنویسید» + Retry | Red banner; retry button |
| 5 | Sheet dismisses | Returns to Tasks List | Task appears at top (domain=auto) | List animates insert |

### Domain Routing Logic (Rule-based)

| Input Keywords | Domain | Type Default |
|----------------|--------|--------------|
| «درس», «آزمون», «تمرین», «واحد» | STUDY | ASSIGNMENT |
| «جلسه», «پروژه», «د Délivrable», «تحویل» | WORK | TASK |
| «عادت», «ورزش», «خونه», «شخصی» | PERSONAL | HABIT_CHECK |

### State Summary

| State | Visual | Duration |
|-------|--------|----------|
| **Typing** | Keyboard + live preview chips | Continuous |
| **Parsing** | Spinner in preview (≤ 200ms) | ≤ 200ms |
| **Preview** | Editable chips card | Until confirm |
| **Saving** | Button spinner | ≤ 300ms |
| **Success** | Toast + haptic | 2s |
| **Error** | Red banner + retry | Until dismissed |

---

## Flow 3: Work Project & Meeting Execution

**Persona:** Working Student, Researcher/Intern, Transitioning Graduate
**Frequency:** Per meeting (daily/weekly)
**Entry Point:** More → Work Vertical → Projects List

### Flow Steps

| Step | User Action | System Response | UI State | Feedback |
|------|-------------|----------------|----------|----------|
| 1 | Navigate More → Work Vertical → Projects | Projects List loads | **Loaded**: Project cards (title, target date, status, progress) | List renders |
| 1a | Empty state | `HamEmptyState` + «پروژه جدید» CTA | **Empty**: Illustration + CTA button | CTA opens Project Form |
| 2 | Tap Project Card | Navigate to Project Detail | **Loaded**: Header (title, status, target date) + Tabs (Tasks, Milestones, Meetings) | Smooth transition |
| 3 | Tap «جلسه جدید» FAB | Meeting Note Form Dialog | **Dialog**: Title, Date/Time, Project (prefilled), Attendees chips, Markdown editor, Action Items list | Dialog slides up |
| 3a | Add Attendees | Tap «+» → Chip input | Chip input row | Keyboard; chip added on enter |
| 3b | Write Notes | Markdown editor (toolbar: bold, list, code) | Markdown preview below | Live preview |
| 3c | Add Action Item | Tap «+ Action Item» → Text input → Enter | Checkbox item added to list | Chip added; haptic |
| 4 | Tap «ذخیره» | Meeting Note saved | **Success Toast**: «جلسه ثبت شد» | Toast; dialog dismisses; Meetings tab updates |
| 5 | Tap Action Item Checkbox | Checkbox toggled | **Checked**: Strikethrough + «تبدیل به تسک؟» CTA | Visual strikethrough |
| 5a | Tap «تبدیل به تسک» | Work Task created (prefilled) | **Success Toast**: «اقدام به تسک تبدیل شد» | Toast; Tasks tab badge updates |
| 6 | Navigate back | Back to Project Detail → Projects List | State preserved | Smooth back transition |

### Action Item Extraction Rules

| Trigger | Condition | Result |
|---------|-----------|--------|
| Checkbox tap | User checks action item | CTA appears: «تبدیل به تسک» |
| CTA tap | User confirms | Work Task created: `title=actionItem`, `projectId=meeting.projectId`, `domain=WORK`, `priority=HIGH` |
| Task created | Auto | `contextId = meeting.projectId`, `milestoneId = null` |

---

## Flow 4: Study Session & Focus Tracking

**Persona:** Working Student, Researcher/Intern
**Frequency:** Per study session (multiple/day)
**Entry Point:** Today Hub → Course Card / Courses List → Course Detail

### Flow Steps

| Step | User Action | System Response | UI State | Feedback |
|------|-------------|----------------|----------|----------|
| 1 | Navigate Course Detail | Course Detail loads | **Loaded**: Course header, sessions, exams, progress bar | Smooth load |
| 2 | Tap «شروع تمرکز» (Pomodoro FAB) | Pomodoro Timer Screen opens | **Timer Screen**: Large circular timer, phase (Focus/Short/Long), Course name | Full screen; screen stays on |
| 3 | Timer runs | Circular progress + countdown | **Running**: Animation + countdown; phase badges (Focus/Short/Long) | Tick sound (optional); haptic at phase change |
| 3a | Background / Lock | Foreground service continues | **Notification**: Timer + controls | Persistent notification |
| 4 | Session ends (Focus) | Phase changes → Short Break | **Phase Change**: Animation + haptic + sound | Strong haptic + sound |
| 4a | Skip Break | Tap «از رد» | Next Focus phase starts | Immediate |
| 5 | Session Complete (all cycles) | Study Log saved | **Success Toast**: «تمرکز ۵۰ دقیقه ثبت شد» | Toast + haptic; Study Log row created |
| 5a | Course Progress | Progress bar updates | Progress bar animates | Smooth animation |
| 6 | Navigate back | Course Detail → Courses List | State preserved | Smooth back |

### Pomodoro Phases (Configurable)

| Phase | Default Duration | Color | Haptic |
|-------|------------------|-------|--------|
| Focus | 25 min | Primary | Medium at end |
| Short Break | 5 min | Secondary | Light |
| Long Break | 15 min | Tertiary | Strong |

**Foreground Service:** `PomodoroService` with `specialUse = "mediaPlayback"` equivalent; `StudyLogGate` prevents background study log writes in DEBUG.

---

## Flow 5: Habit Check-in & Idempotent Streak Tracking

**Persona:** All (Chelleh engine)
**Frequency:** Daily (morning/evening)
**Entry Point:** Today Hub → Habit Ring / Habits List

### Flow Steps

| Step | User Action | System Response | UI State | Feedback |
|------|-------------|----------------|----------|----------|
| 1 | Today Hub loads | Habit Rings render (Chelleh day, streak, progress) | **Loaded**: Rings show day/40, streak, progress arc | Smooth render |
| 1a | Empty (no habits) | `HamEmptyState` + «عادت جدید» CTA | **Empty**: Illustration + CTA | CTA → Habit Wizard |
| 2 | Tap Habit Ring | Habit Check-in Bottom Sheet | **Bottom Sheet**: Habit name, day/40, streak, bite options (Small/Special/Emergency), Check button | Sheet slides up; haptic light |
| 2a | Long press | Habit Detail Dialog | **Dialog**: Full stats, history, edit | Dialog slides up |
| 3 | Select Bite (Small/Special/Emergency) | Bite selected | **Selected**: Ring highlight on chosen bite | Visual ring highlight |
| 4 | Tap «ثبت» | `chellehService.checkIn()` runs | **Processing**: Button spinner | Spinner ≤ 200ms |
| 3a | Success | Habit checked; streak updated; daily_bite inserted | **Success Toast**: «عادت ثبت شد · روز ۱۲» + streak badge | Green toast + haptic; ring updates |
| 3b | Already checked today | **Info Toast**: «امروز قبلا ثبت شده» | Amber toast |
| 3c | Grace Backfill (yesterday) | If enabled & before noon | **Info Toast**: «دیروز با لطف ثبت شد» | Blue toast |
| 4 | Streak milestone (7, 30, 40) | Milestone badge appears | **Milestone Toast**: «آفرین! ۳۰ روز پیوسته» | Celebration animation |
| 5 | Chelleh Complete (Day 40) | New Chelleh auto-created (R6/R7/R8) | **Completion Toast**: «چله کامل شد · попытه ۲ آغاز شد» | Celebration; new ring appears |
| 6 | Navigate back | Today Hub | Rings updated | Smooth |

### Idempotency Guarantees (PD-007, BUG-005 Fix)

| Scenario | Behavior |
|----------|----------|
| Cold start | **Zero mutations** — `evaluateAll()` NOT run on `Application.onCreate` |
| Manual trigger | User taps «ارزیابی چله‌ها» in Settings → `evaluateAll()` runs with toast |
| Scheduled | Daily at 00:05 (configurable) → `evaluateAll()` runs with notification |
| Grace window | Before 12:00 → yesterday backfill allowed |
| Failure attribution | Failed day = actual missed day (not "today") |

---

## Cross-Flow Patterns

| Pattern | Implementation | Used In |
|---------|----------------|---------|
| **Bottom Sheet** | `HamSheet` (single canonical) | Quick-Add, Habit Check-in, Meeting Note (compact), Task Form (compact) |
| **Full-Screen Dialog** | `Dialog` with `DialogProperties(dismissOnBackPress=true)` | Task Form (full), Meeting Note, Note Form |
| **Skeleton Loading** | `HamSkeleton` matching content shape | All async loads |
| **Toast + Haptic** | `Toast` + `HapticFeedback` | All success/error |
| **Error Banner** | `Banner` with retry action | API errors, parse failures |
| **Confirmation** | `AlertDialog` with `onConfirm` / `onDismiss` | Destructive actions (delete, complete) |

---

*Generated as part of Phase 3 UX Gate per AI_HANDOFF.md §8*