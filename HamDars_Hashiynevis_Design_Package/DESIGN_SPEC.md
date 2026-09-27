# HamDars — DESIGN_SPEC.md

## 1. Design intent
Direction: **حاشیه‌نویس**. Mood: آرام · کاغذی · دقیق.

Primary visual idea: the app is a tidy digital study notebook. Warm paper canvas + dark ink + green study marks + restrained terracotta warnings. The right margin rule is the only persistent decorative signature.

## 2. Color tokens — M3-style tonal roles
### Light
| Role | Hex | On |
|---|---|---|
| primary | #315A4A | #FFFFFF |
| primaryContainer | #D7E8DE | #153428 |
| secondary | #8D4A2F | #FFFFFF |
| secondaryContainer | #F3D9CB | #462112 |
| tertiary | #6C657A | #FFFFFF |
| tertiaryContainer | #E4DFEA | #383244 |
| background | #F7F3EB | #1D211F |
| surface | #FFFCF6 | #1D211F |
| surfaceDim | #DDD9D1 | #1D211F |
| surfaceBright | #FFFCF6 | #1D211F |
| surfaceContainerLowest | #FFFFFF | #1D211F |
| surfaceContainerLow | #F2EEE6 | #1D211F |
| surfaceContainer | #ECE8E0 | #1D211F |
| surfaceContainerHigh | #E7E3DB | #1D211F |
| surfaceContainerHighest | #E1DDD5 | #1D211F |
| onSurfaceVariant | #6F756F | — |
| outline | #6F756F | — |
| outlineVariant | #BFC2BA | — |
| error | #A64032 | #FFFFFF |
| errorContainer | #F8DAD4 | #45130D |
| inverseSurface | #2E322F | #F8F7F2 |
| inversePrimary | #A9DCC3 | — |

### Dark
| Role | Hex | On |
|---|---|---|
| primary | #9ED2B8 | #17362A |
| primaryContainer | #315A4A | #E0F2E8 |
| secondary | #E3A78A | #472315 |
| secondaryContainer | #6E3A26 | #FCE3D7 |
| tertiary | #C9C0D5 | #342E3D |
| tertiaryContainer | #51495C | #EFE7F7 |
| background | #171A18 | #EDEBE5 |
| surface | #202420 | #EDEBE5 |
| surfaceDim | #121512 | #EDEBE5 |
| surfaceBright | #2A2E2B | #EDEBE5 |
| surfaceContainerLowest | #0F120F | #EDEBE5 |
| surfaceContainerLow | #1A1E1B | #EDEBE5 |
| surfaceContainer | #202420 | #EDEBE5 |
| surfaceContainerHigh | #2A2E2B | #EDEBE5 |
| surfaceContainerHighest | #343834 | #EDEBE5 |
| onSurfaceVariant | #C1C0BA | — |
| outline | #9A9B94 | — |
| outlineVariant | #474A45 | — |
| error | #FFB4A8 | #561F18 |
| errorContainer | #7F3026 | #FFDAD4 |
| inverseSurface | #EDEBE5 | #2E322F |
| inversePrimary | #315A4A | — |

## 3. Typography — Vazirmatn only
All values are sp / line-height / weight. Body styles use at least 1.6 line-height.

| Token | Size | Line | Weight |
|---|---:|---:|---:|
| displayLarge | ۳۰ | ۳۸ | ۷۰۰ |
| headlineLarge | ۲۴ | ۳۲ | ۷۰۰ |
| headlineMedium | ۲۲ | ۳۰ | ۷۰۰ |
| titleLarge | ۱۸ | ۲۸ | ۷۰۰ |
| titleMedium | ۱۵ | ۲۴ | ۶۰۰ |
| bodyLarge | ۱۵ | ۲۵ | ۴۰۰ |
| bodyMedium | ۱۴ | ۲۳ | ۴۰۰ |
| bodySmall | ۱۲ | ۲۰ | ۴۰۰ |
| labelLarge | ۱۳ | ۲۰ | ۶۰۰ |
| labelMedium | ۱۲ | ۱۹ | ۶۰۰ |
| labelSmall | ۱۱ | ۱۸ | ۶۰۰ |
| numeralHero | ۴۲ | ۴۴ | ۷۰۰ |

Do not use faux bold or alternate Latin UI fonts. Flashcard words may remain Latin text, but the font is still Vazirmatn.

## 4. Spacing
Only 4/8/12/16/24/32/48dp. Recommended screen padding: 24dp. Standard content gap: 16dp. Hero inner padding: 20dp.

## 5. Shape / elevation
- Row: 12dp
- Card: 18dp
- Hero: 22dp
- Bottom sheet top corners: 28dp
- Chip: 999dp
- FAB: 18dp
- Elevation: use tonal contrast first. Max 2 shadow layers globally. Normal surface cards: 0–1dp equivalent. FAB/nav: 3–6dp equivalent.

## 6. Deadline urgency ramp
- normal: surface2 + ink
- soon: #F2D1A6 / on #4E3217 (dark: #644823 / on #FFE4B9)
- urgent: #F8DAD4 / on #45130D (dark: #7F3026 / on #FFDAD4)
- overdue: error role; never rely on color alone — add warning icon + explicit word.

## 7. Motion tokens
| Token | Value | Use |
|---|---|---|
| fast | 120ms | icon/check micro response |
| standard | 180ms | chips, tab, row press |
| emphasized | 300ms | sheet, hero transitions |
| settle | 350ms | completion/reveal |
| standardEasing | cubic-bezier(.2,.0,0,1) | enter/expand |
| emphasizedEasing | cubic-bezier(.05,.7,.1,1) | focus moments |
| exitEasing | cubic-bezier(.3,0,1,1) | dismiss |
| springTactile | dampingRatio=0.78, stiffness=520f | check/FAB press |
| springSoft | dampingRatio=0.9, stiffness=280f | celebration ring |

## 8. Restyle vs new primitives
### Existing M3 components to restyle
Button, FilledTonalButton, OutlinedButton, TextButton, Card, ListItem, AssistChip, FilterChip, InputChip, NavigationBar, NavigationBarItem, FloatingActionButton, ExtendedFloatingActionButton, ModalBottomSheet, TopAppBar, SegmentedButton/SegmentedButtonRow, OutlinedTextField, Snackbar, LinearProgressIndicator, CircularProgressIndicator.

### New lightweight custom composables
- `HamMarginRule`: 4dp right-edge rule + 8dp ticks.
- `HamTimeline`: custom layout around a 2dp vertical rule; content remains Card/Surface.
- `HamDeadlineChip`: AssistChip variant with urgency ramp + icon.
- `HamNumeralHero`: Typography-only hero number with semantic label.
- `HamChellehRing`: Canvas ring with RTL progress direction; no gradients.
- `HamTileMark`: 4-shape corner mark used only on selected vocabulary/report surfaces.
- `HamJalaliDatePicker`: app-owned Jalali picker shell using M3 date-picker-like structure; month/year labels and digits are Persian.

## 9. Core component states
### Buttons
Default: 48dp min height, 14dp radius. Pressed: 120ms scale 0.98 + tonal darken. Disabled: 38% content, 12% container. Loading: preserve width, replace label with 20dp spinner.

### Cards
Default: 0–1dp tonal separation. Pressed: 180ms scale 0.985 and radius +2dp, then settle. Disabled: reduce contrast, never use blur.

### Chips
Default 36dp height. Pressed: 0.98 scale. Selected: container role. Deadline chips use urgency ramp + icon.

### Inputs
Outlined 56dp min height, 14dp radius. Floating label, persistent helper/error region, `aria` equivalent in Compose semantics. Error keeps height reserved to prevent layout jump.

### Bottom sheet
Modal M3 sheet, max width 390dp on phone, 28dp top corners, 24dp side padding, 10dp drag handle. Enter 300ms emphasized; dismiss 180ms exit.

### List rows
48dp minimum target, normal 56–72dp depending content. Chevron always points left visually for forward navigation in RTL. Back arrow points right.

### Progress ring
Minimum 92dp for summary, 224dp hero. Stroke 9dp summary / 12dp hero. Progress fills right-to-left. No radial gradients.

### Navigation bar
72dp visible height in mockups, M3 NavigationBar restyled to paper surface and 4 items. Active destination uses `primaryContainer`.

## 10. AI conversation + settings extensions
### Chat — «گفتگو با همیار»
- Full-screen M3 surface, no modal chat shell.
- User bubbles are **start-side** in RTL (right); AI bubbles are **end-side** (left).
- Timestamp uses Persian digits and 24h formatting.
- AI action confirmation is an in-chat `Card`, never a dialog/modal. It contains: intent line, parsed-field chips, and three actions: `انجام بده` / `ویرایش` / `بی‌خیال`.
- Thinking state uses text `در حال پاسخ‌گویی…` plus three 5dp dots; 120ms stagger, opacity only.
- Online input: `OutlinedTextField` + 48dp send `IconButton`/button; mode chip reads `روی سرور`.
- Local mode input area is replaced by one-line availability message: `چت فقط در حالت اتصال به سرور در دسترسه` + `تنظیمات هوش مصنوعی` link/action.
- Never auto-execute an AI-requested mutation without explicit user confirmation.

### AI settings
- Existing AI settings remain unchanged unless extended below.
- Add a `ListItem` row named `انتخاب مدل`; trailing action `دریافت فهرست مدل‌ها` fetches available models.
- Model picker is a `ModalBottomSheet` with search field, fetched model list, selected checkmark, and refresh action.
- Proxy is a grouped settings section with: enable toggle, type (`HTTP` / `SOCKS5`), host, port, test button.
- When HTTP is selected, reserve an inline warning region stating that HTTP traffic is unencrypted; warning is textual + icon, not color-only.
- Proxy validation keeps error/help space reserved to avoid layout jumps.

## 11. Accessibility
- WCAG AA for text pairs in both themes.
- Minimum 48dp interactive targets.
- Never convey deadline state with color alone.
- Support fontScale 130% verification.
- RTL is semantic, not just mirrored drawing: Saturday is rightmost column; progress fill direction is RTL; swipe direction is mirrored.
