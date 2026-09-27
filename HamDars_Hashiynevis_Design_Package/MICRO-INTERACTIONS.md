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
