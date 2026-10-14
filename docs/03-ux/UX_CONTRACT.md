# HamDars — UX_CONTRACT.md (Phase 3 UX Gate)

> System-wide binding design rules. All implementation must comply.

---

## 1. Navigation Contract

### 3.1 Hub Navigation Rules

| Rule | Specification |
|------|---------------|
| **NC-001** | **Hub ↔ Hub**: `navigate(route) { popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true }` — preserves scroll/state of both hubs |
| **NC-002** | **Hub → Child**: `navigate(route)` — child pushed; back returns to parent with state restored |
| **NC-003** | **Child → Detail**: `navigate(route)` — detail pushed; back returns to parent list with scroll restored |
| **NC-004** | **Deep Link Entry**: `navigate(route) { popUpTo(startDestination) { inclusive = true } }` — clears backstack to root |
| **NC-005** | **Tab Re-selection**: `popBackStack(route, inclusive = true); navigate(route)` — clears child stack, scrolls top, refreshes |
| **NC-006** | **Tab Switch**: `navigate(route) { popUpTo(startDestination) { saveState = true }; launchSingleTop = true; restoreState = true }` — preserves both tab states |
| **NC-007** | **Dialog/Sheet**: `showDialog()` / `showBottomSheet()` — back press dismisses; backdrop tap dismisses; no backstack entry |

### 3.2 Bug-003 Fix: More Tab Hub Navigation

```kotlin
// More tab selection — ALWAYS returns to hub
when (tab.route) {
    "more" -> navController.navigate("more") {
        popUpTo("more") { inclusive = true }  // Force pop to hub, discard children
        launchSingleTop = true
        restoreState = false  // Don't restore child state
    }
    else -> standardTabSwitch(tab.route)
}
```

**Invariant:** Tapping More tab ALWAYS lands on More Hub, never a child.

### 3.3 Bug-004 Fix: Tab Selection on Child Routes

```kotlin
// Tab selection uses prefix match, not exact match
val selected = currentRoute.startsWith(tab.route)
```

| Current Route | Tab Route | `startsWith` | Selected |
|---------------|-----------|-------------|----------|
| `settings` | `more` | false | ✅ More |
| `course/42` | `more` | false | ✅ |
| `task/42` | `tasks` | true | ✅ |

**Invariant:** Active tab always highlighted, even on child routes.

### 3.4 Tab Re-selection Behavior

| Action | Behavior |
|--------|----------|
| Tap active tab | Scroll to top + trigger refresh (pull-to-refresh) |
| Long press tab | No action (reserved) |

---

## 2. State Feedback Contract

### 2.1 Loading States — Mandatory Skeletons

| Screen Type | Skeleton Component | Shape Match |
|-------------|-------------------|-------------|
| Today Hub | `HamSkeleton` — Habit Rings (circular), Task List (card rows), Calendar (grid) | Exact shape match |
| Tasks List | `HamSkeleton` — Card rows (title, meta, badge) | Card height match |
| Course Detail | `HamSkeleton` — Header, Tabs, List items | Section match |
| Vocab Deck | `HamSkeleton` — Card grid (5×4) | Grid match |
| Meeting Note List | `HamSkeleton` — Card rows | Card match |

**Rule:** Every async data surface MUST show skeleton matching final content shape. No spinner-only loading.

### 2.2 Empty States

| Scenario | Component | Content |
|----------|-----------|---------|
| No tasks (filtered) | `HamEmptyState` | Icon: `Icons.Default.Checklist`; Title: «تسکی یافت نشد»; CTA: «تسک جدید» |
| No courses | `HamEmptyState` | Icon: `Icons.Default.School`; Title: «دروسی اضافه نشده»; CTA: «درس جدید» |
| No vocab decks | `HamEmptyState` | Icon: `Icons.Default.Translate`; Title: «دک وی»; CTA: «دک جدید» |
| No projects | `HamEmptyState` | Icon: `Icons.Default.Folder`; Title: «پروژه‌ای وجود ندارد»; CTA: «پروژه جدید» |
| No habits | `HamEmptyState` | Icon: `Icons.Default.FitnessCenter`; Title: «عادت ثبت نشده»; CTA: «عادت جدید» |
| No notes | `HamEmptyState` | Icon: `Icons.Default.Note`; Title: «یادداشتی نیست»; CTA: «یادداشت جدید» |
| Search no results | `HamEmptyState` | Icon: `Icons.Default.Search`; Title: «یافت نشد» |

**Rule:** Every list/collection screen MUST have empty state with CTA where applicable.

### 2.3 Loading States

| Scenario | Component | Behavior |
|----------|-----------|----------|
| Initial load | `HamSkeleton` full-screen | Shimmer; ≤ 500ms |
| Pull-to-refresh | `HamSkeleton` overlay + spinner | Spinner in app bar |
| Pagination | Footer spinner | Inline at list end |
| Form submit | Button spinner | Button disabled; spinner in button |
| AI generation | Inline skeleton | Inline at result area |

### 2.4 Error States

| Scenario | Component | Actions |
|----------|-----------|---------|
| Network error | `HamErrorBanner` | Message + «تلاش مجدد» (retry) + «بازگشت» |
| Parse error (NL) | Inline error banner | «متن قابل تجزیه نیست» + «بازنشانی» |
| Save failed | Inline banner | «ذخیره ناموفق» + «تلاش مجدد» |
| Permission denied | Full-screen dialog | «مجاز نیستید» + «تنظیمات» → Settings |
| Sync failed | Toast + banner | «همگام‌سازی ناموفق» + «تلاش مجدد» |

**Priority:** Empty > Loading > Error > Content

---

## 3. Modal & Sheet Contract

### 3.1 Canonical Components (Bug-011 Fix)

| Component | Use Case | Replaces |
|-----------|----------|----------|
| **`HamSheet`** (Single Canonical) | Bottom sheet: forms, pickers, confirmations, lists | `FormKit.FormSheet`, `HamSheet` (old), `ModalBottomSheet`, `AlertDialog` (simple) |
| **`FullScreenDialog`** | Immersive tasks: Task Form (full), Meeting Note, Note Form, Course Form | `AlertDialog` (complex), custom dialogs |
| **`HamConfirmationDialog`** | Destructive actions: delete, complete, reset | `AlertDialog` (confirm) |

### 3.2 `HamSheet` Specification

| Property | Value |
|----------|-------|
| **Peek Height** | 50% screen height (min 400dp) |
| **Expanded Height** | 90% screen height (max 720dp) |
| **Drag Handle** | Visible, centered, 40×4dp |
| **Backdrop** | 50% alpha, tappable to dismiss |
| **Dismiss Gestures** | Swipe down, backdrop tap, back button |
| **Corner Radius** | 24dp top corners |
| **Animation** | Spring (stiffness=300, damping=30) |
| **Content Padding** | 24dp horizontal, 16dp vertical |
| **Scroll** | Nested scroll inside sheet |

### 3.3 `FullScreenDialog` Specification

| Property | Value |
|----------|-------|
| **Width** | 100% screen width |
| **Height** | 90% screen height (max 720dp) |
| **Dismiss** | Back button, close icon (top-right), swipe down (optional) |
| **Content** | Scrollable column; sticky header + actions |
| **Animation** | Fade + slide up (300ms) |

### 3.4 Dismissal Rules

| Trigger | `HamSheet` | `FullScreenDialog` |
|---------|------------|-------------------|
| Back Button | Dismiss | Dismiss |
| Backdrop Tap | Dismiss | Dismiss (optional) |
| Swipe Down | Dismiss | Optional |
| Outside Tap | Dismiss (backdrop) | No (modal) |
| Action Confirm | Dismiss + callback | Dismiss + callback |

### 3.5 Migration Map (Bug-011 Fix)

| Legacy Component | Migrated To | Status |
|------------------|-------------|--------|
| `FormKit.FormSheet` | `HamSheet` | ✅ Migrated |
| `HamSheet` (old) | `HamSheet` (new) | ✅ Consolidated |
| `ModalBottomSheet` (bare) | `HamSheet` | ✅ Migrated |
| `AlertDialog` (simple) | `HamConfirmationDialog` | ✅ Migrated |
| `AlertDialog` (complex) | `FullScreenDialog` | ✅ Migrated |
| Screen-local sheets | `HamSheet` | ✅ Migrated |

---

## 4. Form & Input Contract

### 4.1 Input Behavior

| Rule | Specification |
|------|---------------|
| **IF-001** | Inline validation on blur + submit; error text below field |
| **IF-002** | Auto-focus first field on dialog/sheet open |
| **IF-003** | IME Action: `next` → focus next field; `done` → submit form |
| **IF-004** | Persian digits: `toLatinDigits()` before parse; `toPersianDigits()` for display |
| **IF-005** | Inline validation on blur + submit; error below field in red |
| **IF-006** | Character counter for limited fields (e.g., 200 chars) |
| **IF-007** | Date/Time pickers: Jalali picker (custom), 24h time picker |

### 4.2 Field Types

| Field Type | Component | Validation |
|------------|-----------|------------|
| Text (title) | `OutlinedTextField` | Required, max 100 chars |
| Multiline (notes) | `OutlinedTextField` (multiline) | Optional, max 5000 chars |
| Date | `JalaliDatePicker` | Required; Jalali calendar |
| Time | `TimePicker` (24h) | Optional |
| Priority | `SegmentedButton` (Low/Med/High) | Required |
| Type | `DropdownMenu` | Required |
| Course/Project | `Autocomplete` (searchable) | Optional FK |
| Checkbox (action items) | `Checkbox` | Toggle |
| Chip (attendees, tags) | `Chip` (input + enter) | Add on Enter |

### 4.3 Validation Patterns

| Field | Rule | Error Message |
|-------|------|---------------|
| Title | Required, 1-100 chars | «عنوان الزامی است» / «حداکثر ۱۰۰ کاراکتر» |
| Due Date | Valid Jalali date | «تاریخ معتبر نیست» |
| Estimate | Positive integer ≤ 480 | «برآورد نامعتبر» |
| Email | RFC 5322 | «ایمیل معتبر نیست» |
| URL | Valid URL | «آدرس معتبر نیست» |

---

## 5. Accessibility & Touch Target Contract

### 5.1 Touch Targets

| Element | Minimum Size | Implementation |
|---------|--------------|----------------|
| Icon Button | 48×48 dp | `Modifier.size(48.dp)` + `Modifier.clip(CircleShape)` |
| Button | 48dp height | `Modifier.minimumInteractiveComponentSize()` |
| List Item | 48dp height | `Modifier.fillMaxWidth().heightIn(min = 48.dp)` |
| Chip | 32dp height | `Modifier.height(32.dp)` |
| Tab Bar Item | 48dp height | `NavigationBarItemDefaults.MinTouchTargetSize` |

### 5.2 Content Descriptions

| Element | Required | Format |
|---------|----------|--------|
| Icon Button | ✅ | `contentDescription = stringResource(id)` |
| Icon + Text Button | ✅ (icon only) | `contentDescription = label` |
| Image | ✅ | `contentDescription = altText` |
| Decorative Icon | ❌ | `contentDescription = null` + `clearAndSetSemantics {}` |
| Clickable Row | ✅ | `Modifier.semantics { role = Role.Button; contentDescription = label }` |

### 5.3 TalkBack Traversal (RTL)

| Screen | Traversal Order (RTL) |
|--------|----------------------|
| Today Hub | Header (Domain Switcher) → Greeting → Habit Rings (right→left) → Task List (top→bottom) → Bottom Nav (right→left) |
| Tasks List | Header (Filter Chips) → FAB → Task List (top→bottom) → Bottom Nav |
| Task Detail | Header (Back) → Title → Fields (top→bottom) → Actions (bottom) |
| Calendar Month | Header (Month/Year) → Grid (top-right → bottom-left) → Bottom Nav |
| Task List Item | Title → Domain Badge → Due Date → Priority → Actions |

### 5.4 Live Regions (Async Results)

| Trigger | Live Region | Text |
|---------|-------------|------|
| Planner success | `LiveRegionMode.Polite` | «برنامه هفته چیده شد · ۷ بلاک» |
| Habit check-in | `LiveRegionMode.Polite` | «عادت ثبت شد · روز ۱۲» |
| Task complete | `LiveRegionMode.Polite` | «تسک انجام شد» |
| Backup complete | `LiveRegionMode.Assertive` | «پشتیبان‌گیری کامل شد» |
| AI response | `LiveRegionMode.Polite` | AI response text |
| Error | `LiveRegionMode.Assertive` | Error message |

---

## 6. RTL & Localization Contract

### 6.1 Layout Direction

```kotlin
// Theme.kt
CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    App()
}
```

### 6.2 Persian Numerals

| Direction | Function | Usage |
|-----------|----------|-------|
| Display | `PersianDigits.toPersian(text)` | All user-visible numbers |
| Parse | `toLatinDigits()` | All user input before parse |
| Date | `JalaliDate.toPersianString()` | All dates |
| Time | `PersianDigits.time()` | All times |

### 6.3 Font & Shaping

| Element | Specification |
|---------|---------------|
| **Font Family** | `Vazirmatn` (variable font, loaded via `FontFamily`) |
| **Font Weights** | Light(300), Regular(400), Medium(500), SemiBold(600), Bold(700) |
| **Shaping** | HarfBuzz via `AndroidFont` — automatic for Persian/Arabic |
| **Line Height** | 1.6x (body), 1.4x (caption) |

### 6.4 Bidirectional Layout

| Property | Rule |
|----------|------|
| **Padding** | Use `start`/`end` (not left/right) — `Modifier.padding(start=16.dp, end=16.dp)` |
| **Margin** | Use `start`/`end` |
| **Alignment** | `Alignment.Start` = RTL right; `Alignment.End` = RTL left |
| **Icon Mirroring** | `autoMirrored = true` for directional icons (arrow, chevron) |
| **Text Alignment** | `TextAlign.Start` = RTL right; `TextAlign.End` = RTL left |

### 6.5 Persian Numeral Conversion

```kotlin
// Extension functions
fun String.toLatinDigits(): String = PersianDigits.toLatin(this)
fun String.toPersianDigits(): String = PersianDigits.toPersian(this)

// Usage
val userInput = "۱۴۰۳/۰۱/۰۱".toLatinDigits() // "1403/01/01"
val display = 1403.toPersianDigits() // "۱۴۰۳"
```

---

*Generated as part of Phase 3 UX Gate per AI_HANDOFF.md §8*