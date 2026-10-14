# HamDars — Screen Inventory

Maps every Phase 3 screen to its mockup reference, component breakdown, and visual acceptance criteria. Based on INFORMATION_ARCHITECTURE.md.

| Screen | Route | Mockup | Component Breakdown | Visual Acceptance Criteria |
|--------|-------|--------|---------------------|----------------------------|
| Today Hub | today | 01-today.png | margin rule, hero next-event, habit rings, FAB bottom-left, domain switcher, bottom nav | RTL: margin rule right edge, FAB physical left, timeline start-order, bubbles: user start-side (right), AI end-side (left) |
| Tasks | tasks | 03-tasks.png | task list, domain-filterable chips, FAB, empty state | RTL: margin rule, FAB left, chips start-order, action icons |
| Calendar | calendar | 02-timetable.png | Jalali grid, week view, day agenda, bottom nav | RTL: Saturday rightmost, progress RTL fill |
| More Hub | more | 11-more.png | domain verticals (Study/Work/Personal), settings gateway | RTL: domain switcher dropdown, Saturday rightmost |
| Study Vertical | courses/vocab | 05-vocab-decks.png / 13-empty-courses.png | courses list, vocab decks, review sessions, empty states | RTL: text right-aligned, margin rule, FAB left |
| Work Vertical | projects/meetings | 17-component-gallery.png | projects list, meeting notes, milestones | RTL: progress fill direction, margin rule |
| AI Chat | chat | 18-chat.png | user bubbles, AI bubbles, action card (3 actions), thinking dots, input bar, mode chip | **Critical RTL**: bubbles user right/AI left, action card primary rightmost, progress RTL, margin rule |
| AI Settings | ai-settings | 19-ai-settings.png | model picker, proxy section, badge recommendations | RTL: search field direction, radio trailing mark |
| Pomodoro | pomodoro | 09-pomodoro.png | timer ring, session progress, start/stop | RTL: progress ring fills right-to-left, FAB left |
| Empty states | various | 13-16-empty-*.png | empty-state SVG illustrations | RTL: geometry mirrors correctly, Persian digits |
| Settings | settings | 11-more.png (settings sub-section) | general, pomodoro, chelleh, vocab, AI, web-remote | RTL: list navigation order, margin rule |
| Onboarding | onboarding | 12-onboarding.png | welcome flow, feature highlights | RTL: headline alignment, FAB position |

---

## Detailed Screen Specifications

### 1. Today Hub (`today`)
- **Mockup:** `docs/design/reference/01-today.png` (both themes)
- **Key Components:**
  - `HamMarginRule` — 4dp right edge + 8dp ticks at timeline moments
  - Hero next-event card (22dp radius, primaryContainer background)
  - `HamHabitRing` / `HamChellehRing` — 92dp summary rings, RTL fill
  - FAB — ExtendedFloatingActionButton "تسک جدید", primary, bottom-left (physical left)
  - Domain switcher — segmented control (Study/Work/Personal)
  - Bottom nav — 72dp, active uses primaryContainer
- **RTL Walk Elements:** margin rule (right), FAB (bottom-left), timeline (start-order), bubbles (user right/AI left)
- **Font Scale 130%:** Hero text wraps gracefully, rings maintain 92dp min, FAB label readable

### 2. Tasks (`tasks`)
- **Mockup:** `docs/design/reference/03-tasks.png`
- **Key Components:**
  - Task list — LazyColumn, 48dp min row height, chevron left (RTL forward)
  - Domain filter chips — FilterChip, 36dp, selected = container role
  - FAB — bottom-left, "تسک جدید"
  - Empty state — HamEmptyState Canvas, currentColor → --p
- **RTL Walk Elements:** margin rule (right), FAB (left), chips (start-order), action icons (mirrored)
- **Font Scale 130%:** Row height expands to 58dp+, chips wrap, FAB label fits

### 3. Calendar (`calendar`)
- **Mockup:** `docs/design/reference/02-timetable.png`
- **Key Components:**
  - Jalali grid — Saturday rightmost column (index 0)
  - Week view — horizontal scroll, RTL progress fill on day blocks
  - Day agenda — timeline with HamTimeline (2dp vertical rule, start-side)
  - Bottom nav — consistent
- **RTL Walk Elements:** Saturday rightmost, progress RTL fill, timeline inset start-side
- **Font Scale 130%:** Day labels wrap, grid cells maintain touch targets

### 4. More Hub (`more`)
- **Mockup:** `docs/design/reference/11-more.png`
- **Key Components:**
  - Domain verticals — 3 cards (Study/Work/Personal) with domain accent containers
  - Settings gateway — list rows, chevron left (RTL forward)
  - Margin rule — right edge
- **RTL Walk Elements:** domain switcher dropdown (start-side), Saturday rightmost in any sub-calendar
- **Font Scale 130%:** Card text wraps, list rows expand

### 5. Study Vertical (`courses/vocab`)
- **Mockups:** `docs/design/reference/05-vocab-decks.png`, `13-empty-courses.png`
- **Key Components:**
  - Courses list — cards, 18dp radius, domain accent (studyPrimaryContainer)
  - Vocab decks — deck rows with due/new counts, leech badge (tertiary)
  - Review sessions — flashcard screen (08-vocab-review.png), rotateY flip
  - Empty states — Canvas illustrations, Persian digits
- **RTL Walk Elements:** text right-aligned, margin rule right, FAB left
- **Font Scale 130%:** Counter chips wrap, deck row height expands

### 6. Work Vertical (`projects/meetings`)
- **Mockup:** `docs/design/reference/17-component-gallery.png`
- **Key Components:**
  - Projects list — cards with progress rings (workPrimary, RTL fill)
  - Meeting notes — list rows, timeline inset
  - Milestones — deadline chips with urgency ramp
- **RTL Walk Elements:** progress fill RTL, margin rule right
- **Font Scale 130%:** Progress ring labels wrap, chip text fits

### 7. AI Chat (`chat`) — **Critical RTL**
- **Mockup:** `docs/design/reference/18-chat.png`
- **Key Components:**
  - User bubbles — Alignment.TopStart (right in RTL), tail top-start
  - AI bubbles — Alignment.TopEnd (left in RTL), tail top-end
  - Action card — Card with 3-column grid: "انجام بده" · "ویرایش" · "بی‌خیال" (primary rightmost = first in DOM)
  - Thinking dots — 3×5dp dots, 120ms stagger, opacity only
  - Input bar — OutlinedTextField 56dp + 48dp send IconButton
  - Mode chip — "روی سرور" / "روی دستگاه", labelMedium
- **RTL Walk Elements (ALL CRITICAL):**
  - Bubbles: user right / AI left (verified via accessibility tree, not eye)
  - Action card: primary rightmost (DOM order = visual right in forced RTL)
  - Progress rings: RTL fill (Canvas explicit)
  - Margin rule: right edge
  - Input: send button left (RTL), mode chip start-side
- **Font Scale 130%:** Mode chip "روی سرور" fits single line (was wrapping), bubbles expand

### 8. AI Settings (`ai-settings`)
- **Mockup:** `docs/design/reference/19-ai-settings.png`
- **Key Components:**
  - Model picker — HamSheet (ModalBottomSheet), search field, radio selection (check leading + check_circle trailing), refresh action, recommended badge "سریع · پیشنهاد هم‌درس"
  - Proxy sub-screen — summary row "فعال" + host:port, "آزمون اتصال" button (full path: proxy + auth + max_tokens=5)
  - Settings list layout — icon + title + subtitle + trailing chevron (not stacked cards)
- **RTL Walk Elements:** search field direction (RTL), radio trailing mark (left), list chevron left (forward)
- **Font Scale 130%:** Search field expands, model names wrap, proxy fields fit

### 9. Pomodoro (`pomodoro`)
- **Mockup:** `docs/design/reference/09-pomodoro.png`
- **Key Components:**
  - Timer ring — 224dp hero, 12dp stroke, RTL fill, springSoft celebration
  - Session progress — linear or ring, RTL direction
  - Start/Stop — FAB primary, bottom-left
- **RTL Walk Elements:** progress ring fills RTL, FAB left
- **Font Scale 130%:** Timer numerals (numeralHero 42sp) fit, session text wraps

### 10. Empty States (various)
- **Mockups:** `docs/design/reference/13-empty-courses.png`, `14-empty-tasks.png`, `15-empty-vocab.png`, `16-empty-report.png`
- **Key Components:**
  - Canvas illustrations ported 1:1 from 180x150 SVG grid
  - currentColor maps to outline; accent via --p/--s/--t custom properties
  - Persian digits in any numbers
- **RTL Walk Elements:** geometry mirrors correctly (no hardcoded left/right)
- **Font Scale 130%:** Illustration scales, text wraps

### 11. Settings (`settings`)
- **Mockup:** `docs/design/reference/11-more.png` (settings sub-section)
- **Key Components:**
  - List sections: general, pomodoro, chelleh, vocab, AI, web-remote
  - ListItem rows with trailing chevron (left in RTL)
  - Margin rule right edge
- **RTL Walk Elements:** list navigation order (RTL), margin rule
- **Font Scale 130%:** Row height expands, text wraps

### 12. Onboarding (`onboarding`)
- **Mockup:** `docs/design/reference/12-onboarding.png`
- **Key Components:**
  - Welcome flow — pager, headline alignment (RTL start)
  - Feature highlights — cards with illustrations
  - FAB — bottom-left, primary
- **RTL Walk Elements:** headline alignment (right), FAB position (left)
- **Font Scale 130%:** Headlines wrap, pager indicators maintain position

---

## Mockup Reference Index

All mockups at `docs/design/reference/` (19 PNGs, both themes rendered):

| # | File | Screen |
|---|------|--------|
| 01 | 01-today.png | Today Hub |
| 02 | 02-timetable.png | Calendar |
| 03 | 03-tasks.png | Tasks |
| 04 | 04-task-form.png | Task Form |
| 05 | 05-vocab-decks.png | Vocab Decks |
| 06 | 06-vocab-deck.png | Vocab Deck Page |
| 07 | 07-vocab-bulk-add.png | Vocab Bulk Add |
| 08 | 08-vocab-review.png | Vocab Review |
| 09 | 09-pomodoro.png | Pomodoro |
| 10 | 10-weekly-report.png | Weekly Report |
| 11 | 11-more.png | More Hub / Settings |
| 12 | 12-onboarding.png | Onboarding |
| 13 | 13-empty-courses.png | Empty Courses |
| 14 | 14-empty-tasks.png | Empty Tasks |
| 15 | 15-empty-vocab.png | Empty Vocab |
| 16 | 16-empty-report.png | Empty Report |
| 17 | 17-component-gallery.png | Component Gallery / Work Vertical |
| 18 | 18-chat.png | AI Chat |
| 19 | 19-ai-settings.png | AI Settings |

---

## Verification Protocol (Per Screen)

For each screen, before any polish:
1. Render screen on device (both themes)
2. Capture `uiautomator dump` for accessibility tree verification
3. Walk RTL-prone elements against mockup PNG:
   - Margin rule alignment
   - FAB position
   - Timeline/bubble/action-card sides
   - Progress fill direction
   - Grid/navigation order
4. Run fontScale 130% sweep (via `tooling/fontscale_sweep.py` or manual)
5. Document any deviations in commit message (name RTL-prone elements checked)

Reference: `docs/design/DESIGN_PACKAGE_AUDIT.md` GAP-4, DESIGN_SPEC.md §11