# DESIGN_V5.md — «لاجورد» (Lazhvard)

> Replaces "Blossom" v3 and «حاشیه‌نویس». Branch `ui-redesign`.
> Nothing here has been compiled or run on a device (see `docs/TODO.md`, L8).

## Brief

- **Product:** HamDars — a Persian-first study and work planner: tasks,
  timetable, courses, vocab flashcards, pomodoro, 40-day chelleh, habits,
  notes, work projects, AI quick-add and chat.
- **Audience:** one Persian-speaking student/professional who opens the app many
  times a day, usually one-handed, often at night.
- **Primary job:** answer «الان باید چه کار کنم؟» in one glance, then get out of the way.

## Plan

**Color (named, light / dark)**

| Name | Light | Dark | Role |
|---|---|---|---|
| لاجورد (lapis) | `#2748B8` | `#8FA8FF` | primary actions, selection |
| مرکب (ink) | `#14204A` | `#E8ECF8` | text |
| چینی (porcelain) | `#EEF1F6` | `#0D1226` | background |
| زعفران (saffron) | `#E6A100` | `#FFC445` | "now" only: current time, active timer, today |
| فیروزه (turquoise) | `#13897F` | `#4FD1C5` | done / success |
| عنّابی (jujube) | `#B3382F` | `#FF8A80` | deadlines / destructive only |

Surfaces step through porcelain tints (no pure white, no cream, no shadows in
dark; tonal elevation instead).

**Type:** Vazirmatn only (already bundled, real weights only). Hierarchy comes
from size and weight contrast, not a second face: day title 32/700, headline
24/700, title 17/600, body 15/400 ×1.7, label 13/500. Numbers use Persian digits.

**Layout concept — «ریسمان زمان» (the time thread):** the app is organised
around a thin vertical thread on the start edge. Today is the thread itself:
tasks, sessions and pomodoros hang on it in time order, and a saffron dot marks
the present. Other screens reuse the thread as a list spine where order matters
(timetable, chelleh days, vocab review queue) and drop it where it doesn't.

```
 RTL, 360dp
 ┌──────────────────────────┐
 │  شنبه ۱۸ آبان      ◈ ۴/۷ │  title + one tile medallion
 │                          │
 │  ●─ ۰۸:۰۰  ریاضی ۲       │  thread on the start edge
 │  │   جلسه ۹۰ دقیقه       │
 │  ◉─ اکنون                 │  saffron dot = now
 │  │   تمرین فصل ۳  ✓       │
 │  ○─ ۱۴:۳۰  واژگان         │
 │                          │
 │ [ امروز  کارها  تقویم  ⋯ ]│  nav
 └──────────────────────────┘
```

Alignment: start-aligned everywhere (RTL physical right); numerals and times
inline in text direction; no centered body copy.

**Principles**
1. **One memorable thing:** the eight-point tile medallion on Today that fills
   as the day's tasks complete. Everything else is quiet.
2. **Rows, not cards.** Content sits on the background separated by space and a
   hairline; cards only for things that are objects (a flashcard, a draft).
3. **Color is a signal.** Saffron means *now*, turquoise *done*, jujube *late or
   destructive*. Lapis is the only decorative-looking color and appears on
   actions and selection only.
4. **Motion answers touch.** Check, sheet, tab and flip animations stay;
   nothing animates on load except the medallion fill on first open of the day.
5. **Words are plain:** sentence case, verbs on buttons («ذخیره»، «افزودن تسک»),
   errors say what to fix. Terminology follows `README.md`.

## Review against the brief

- Cream + terracotta default? No: cool porcelain + lapis. The old terracotta
  role became jujube and is restricted to lateness.
- Identical rounded cards everywhere? No: rows + one card type.
- Could this be any planner? The time thread + tile medallion are specific to a
  day-structured, Persian-numeral planner, and the palette is drawn from
  lapis/saffron/turquoise tile work, not generic "blue + orange".
- Changed after review: dropped a second display typeface (couldn't ship a
  verified font from this sandbox, and one family keeps Persian metrics honest);
  moved saffron from "accent everywhere" to "now only" so it keeps meaning.

## Hard rules inherited from `AGENTS.md`

RTL checked per screen before polish (alignment side, gesture direction, canvas
direction for rings, reading order, start/end padding); 48dp targets; Persian
contentDescriptions on icon-only buttons; tokens only, no raw hex outside the
theme; 130% font verified; only values from the token files.
