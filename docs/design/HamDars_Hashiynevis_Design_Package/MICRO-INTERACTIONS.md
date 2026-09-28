# HamDars — MICRO-INTERACTIONS.md

## Emotional contract
Every motion should make HamDars feel like a well-made notebook responding to the hand: immediate, quiet, tactile. Never playful for its own sake.

| Interaction | Motion | Emotional message |
|---|---|---|
| Task check | 120ms icon spring, `dampingRatio=.78`, `stiffness=520`; title strike-through fades in 180ms | «همین یک قدم هم جلو رفت.» |
| Card press | 180ms ease, scale 0.985, radius +2dp; return 180ms | «این صفحه با لمس تو زنده است.» |
| Tab switch | 180ms standard easing; active container grows from center | «جا‌به‌جایی سریع و بی‌اصطکاک است.» |
| Flashcard flip | 300ms emphasized; 3D-free visual swap using crossfade + slight x translation to avoid heavy rendering | «کنجکاوی پاداش فوری دارد.» |
| Sheet open | 300ms emphasized, scrim 0→32%, content translate 24→0dp | «یک کار تازه وارد مرکز توجه شد.» |
| Deadline chip ramp | 180ms color/shape interpolation when remaining-time bucket changes | «موعد نزدیک است؛ بدون ترساندن.» |
| Empty-state float | 2500ms loop, ±3dp vertical only, paused under reduced motion | «اینجا خالی است، اما بی‌هدف نیست.» |
| Swipe-delete + undo | 250ms swipe, 180ms collapse, Snackbar 4s | «اشتباه قابل برگشت است.» |
| Chelleh day 40 | 350ms ring settles with `springSoft`; 300ms 3-step mark reveal | «چهل روز واقعاً دیده شد.» |
| Graduation celebration | 320ms mark morph + 2 restrained confetti bursts, no more than 2 shadow layers | «این دستاورد ارزش مکث دارد.» |

## Reduced motion
Respect system reduced-motion / animator duration scale. Replace spring with opacity + color transitions, keep all semantic feedback.

## Celebration Lottie guidance (optional)
Use only lightweight, monochrome/brand-palette animations from lottiefiles.com and audit licensing before shipping. Suggested concepts: `paper-check`, `study-star`, `chellleh-ribbon`. Keep each under ~100KB when possible.

## RTL interaction notes
Swipe gestures that expose destructive actions should feel natural in RTL: reveal the action from the left edge when the user swipes the row left. Back navigation arrow remains visually right-pointing. Horizontal pager direction is mirrored so next content is entered from the left.


## AI conversation + settings
### Chat message arrival
- 180ms, standard easing: bubble enters with 8dp vertical offset -> 0 and opacity 0 -> 1.
- Emotional message: «همیار حاضر و قابل‌فهم است، نه نمایشی.»
### Thinking dots
- 120ms per-dot opacity pulse, stagger 60ms, no movement/blur.
- Emotional message: «در حال پردازش است، اما کاربر را معطل و عصبی نمی‌کند.»
### Action-confirmation card
- 180ms emphasized entrance; parsed chips reveal 40ms apart, then settle.
- Emotional message: «هوش مصنوعی قبل از دست‌زدن به برنامه، نیتش را شفاف می‌کند.»
### Confirm / edit / cancel
- Confirm: tactile spring (`dampingRatio=.78`, `stiffness=520`) on icon/state; success settles in 180ms.
- Edit: sheet opens in 300ms emphasized.
- Cancel: card collapses in 180ms exit and leaves a small textual status.
- Emotional message: «اختیار همیشه دست دانشجو می‌ماند.»
### Local-mode availability
- 180ms crossfade only when mode switches; no fake disabled input.
- Emotional message: «محدودیت اتصال صریح و محترمانه است، نه گمراه‌کننده.»
### Model picker
- Sheet 300ms emphasized; selected row checkmark uses 120ms spring; refresh uses 180ms rotation/alpha cue only.
- Emotional message: «انتخاب فنی پیچیده، خوانا و قابل‌کنترل می‌ماند.»
### Proxy test
- Button enters loading without width change; 180ms result reveal; success/error copy stays inline.
- Emotional message: «اتصال قابل‌اعتماد یعنی قبل از ادامه، مسیر را امتحان می‌کنیم.»
