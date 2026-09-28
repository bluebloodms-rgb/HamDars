# HamDars — BUILD_PROMPT.md

You are implementing the **HamDars / هم‌درس** Android UI redesign in an existing Kotlin + Jetpack Compose + Material 3 + Hilt + Room application. Do **not** rebuild the architecture. The existing token/component system is authoritative for business behavior; your task is to RESTYLE it to the HamDars **حاشیه‌نویس** design direction.

## Non-negotiable design source
Use these files as the visual source of truth:
- `DESIGN_SPEC.md`
- `MICRO-INTERACTIONS.md`
- `mockups/*.html`
- `assets/*.svg`

Material 3 already provides the required primitives. Current Android docs confirm Material 3 theming is centered on color scheme, typography, and shapes, and Compose Material 3 includes the required buttons, cards, chips, FAB, navigation, text fields, sheets, progress, and related components. The stable Material 3 release is currently 1.4.0 as of Sep 23, 2026; pin the project-compatible version rather than blindly upgrading.

## Token-files-only rule
During Phase 1, modify **only** token/theme files. No screen logic, ViewModels, navigation, Room, Hilt, or domain changes. Establish the visual system first, then migrate through shared components.

## Paste-ready token files
### Theme.kt
```kotlin
package your.package.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF315A4A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E8DE),
    onPrimaryContainer = Color(0xFF153428),
    secondary = Color(0xFF8D4A2F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3D9CB),
    onSecondaryContainer = Color(0xFF462112),
    tertiary = Color(0xFF6C657A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4DFEA),
    onTertiaryContainer = Color(0xFF383244),
    background = Color(0xFFF7F3EB),
    onBackground = Color(0xFF1D211F),
    surface = Color(0xFFFFFCF6),
    onSurface = Color(0xFF1D211F),
    surfaceVariant = Color(0xFFEEE7D9),
    onSurfaceVariant = Color(0xFF424741),
    outline = Color(0xFF6F756F),
    outlineVariant = Color(0xFFBFC2BA),
    error = Color(0xFFA64032),
    onError = Color.White,
    errorContainer = Color(0xFFF8DAD4),
    onErrorContainer = Color(0xFF45130D),
    inverseSurface = Color(0xFF2E322F),
    inverseOnSurface = Color(0xFFF8F7F2),
    inversePrimary = Color(0xFFA9DCC3),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9ED2B8),
    onPrimary = Color(0xFF17362A),
    primaryContainer = Color(0xFF315A4A),
    onPrimaryContainer = Color(0xFFE0F2E8),
    secondary = Color(0xFFE3A78A),
    onSecondary = Color(0xFF472315),
    secondaryContainer = Color(0xFF6E3A26),
    onSecondaryContainer = Color(0xFFFCE3D7),
    tertiary = Color(0xFFC9C0D5),
    onTertiary = Color(0xFF342E3D),
    tertiaryContainer = Color(0xFF51495C),
    onTertiaryContainer = Color(0xFFEFE7F7),
    background = Color(0xFF171A18),
    onBackground = Color(0xFFEDEBE5),
    surface = Color(0xFF202420),
    onSurface = Color(0xFFEDEBE5),
    surfaceVariant = Color(0xFF2A2D28),
    onSurfaceVariant = Color(0xFFD7D9D4),
    outline = Color(0xFF9A9B94),
    outlineVariant = Color(0xFF474A45),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF561F18),
    errorContainer = Color(0xFF7F3026),
    onErrorContainer = Color(0xFFFFDAD4),
    inverseSurface = Color(0xFFEDEBE5),
    inverseOnSurface = Color(0xFF2E322F),
    inversePrimary = Color(0xFF315A4A),
)

@Composable
fun HamDarsTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = HamDarsTypography,
        shapes = HamDarsShapes,
        content = content,
    )
}
```

### Type.kt
```kotlin
package your.package.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Vazirmatn = FontFamily(/* wire existing project Vazirmatn 400/500/600/700 resources */)

val HamDarsTypography = Typography(
    displayLarge = TextStyle(Vazirmatn, 30.sp, 38.sp, FontWeight.Bold),
    headlineLarge = TextStyle(Vazirmatn, 24.sp, 32.sp, FontWeight.Bold),
    headlineMedium = TextStyle(Vazirmatn, 22.sp, 30.sp, FontWeight.Bold),
    titleLarge = TextStyle(Vazirmatn, 18.sp, 28.sp, FontWeight.Bold),
    titleMedium = TextStyle(Vazirmatn, 15.sp, 24.sp, FontWeight.SemiBold),
    bodyLarge = TextStyle(Vazirmatn, 15.sp, 25.sp, FontWeight.Normal),
    bodyMedium = TextStyle(Vazirmatn, 14.sp, 23.sp, FontWeight.Normal),
    bodySmall = TextStyle(Vazirmatn, 12.sp, 20.sp, FontWeight.Normal),
    labelLarge = TextStyle(Vazirmatn, 13.sp, 20.sp, FontWeight.SemiBold),
    labelMedium = TextStyle(Vazirmatn, 12.sp, 19.sp, FontWeight.SemiBold),
    labelSmall = TextStyle(Vazirmatn, 11.sp, 18.sp, FontWeight.SemiBold),
)

val HamNumeralHero = TextStyle(Vazirmatn, 42.sp, 44.sp, FontWeight.Bold)
```

### Motion.kt
```kotlin
package your.package.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object HamMotion {
    val fast = tween<Float>(120, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
    val standard = tween<Float>(180, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
    val emphasized = tween<Float>(300, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))
    val settle = tween<Float>(350, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))
    val tactile = spring<Float>(dampingRatio = 0.78f, stiffness = 520f)
    val soft = spring<Float>(dampingRatio = 0.9f, stiffness = 280f)
}
```

## HTML → Compose mapping
| HTML mockup | Compose owner |
|---|---|
| `.hero` | `Card` / `ElevatedCard` variant `HamHeroCard` |
| `.chip` | `AssistChip` / `FilterChip` variant `HamDeadlineChip` |
| `.row` | `ListItem` variant `HamListRow` |
| `.nav` | `NavigationBar` + `NavigationBarItem` |
| `.fab` | `FloatingActionButton` |
| `.sheet` | `ModalBottomSheet` |
| `.field` | `OutlinedTextField` / maintained project field |
| `.seg` | `SegmentedButtonRow` / segmented buttons |
| `.bubble.user/.bubble.ai` | custom `HamChatBubble` around M3 `Surface`/`Card`, start/end aligned by RTL |
| `.action-card` | `Card` variant `HamAiActionCard` (in-chat confirmation, not dialog) |
| `.input` / `.send` | `OutlinedTextField` + 48dp send button |
| `.sheet` / `.model` | `ModalBottomSheet` + `ListItem`/`RadioButton`/checkmark rows |
| `.warning` | `Card`/`Surface` inline warning variant |
| `.ring-xl/.ring-sm` | custom `Canvas` progress ring |
| `.timeline` | custom layout + M3 `Card` children |
| `.margin-rule` | custom `HamMarginRule` |
| `.calendar` | custom grid of M3 surfaces; Saturday rightmost |

## AI extension requirements
### Chat screen — «گفتگو با همیار»
- Add a full-screen RTL conversation using shared M3 surfaces and existing chat/domain components where present.
- User bubbles align to RTL start-side (right); AI bubbles align end-side (left).
- Render timestamps with Persian digits.
- AI mutations must never execute immediately. Render an in-chat `Card` containing the intended action, parsed chips, and `انجام بده` / `ویرایش` / `بی‌خیال`. This is not a modal.
- Thinking state: `در حال پاسخ‌گویی…` with lightweight opacity-dot animation.
- Server mode: message field + send action + mode chip `روی سرور`.
- Local mode: replace the composer with `چت فقط در حالت اتصال به سرور در دسترسه` and an action to AI settings. Do not render a fake disabled text field.

### AI settings extension
- Preserve all existing AI settings. Add `انتخاب مدل` with `دریافت فهرست مدل‌ها`.
- Fetching the model list opens/updates an M3 `ModalBottomSheet`: search, fetched model list, selected checkmark, refresh.
- Add a `پروکسی` group: enabled toggle, type segmented control/selection (`HTTP` / `SOCKS5`), host, port, test button.
- When type is HTTP, show a reserved inline cleartext warning with icon + explanatory text.
- Keep validation and loading geometry stable.

## Phased plan
### Phase 1 — tokens
1. Apply `Theme.kt`, `Type.kt`, `Motion.kt`.
2. Verify no screen behavior changes.

### Phase 2 — shared components
1. Restyle existing shared components, not screen-local duplicates.
2. Add `HamMarginRule`, `HamTimeline`, `HamDeadlineChip`, `HamNumeralHero`, `HamChellehRing`.
3. Regenerate the debug/component gallery.

### Phase 3 — screens
Implement one screen at a time, **starting with Today**, in this order:
1. Today
2. Timetable
3. Tasks
4. Task form
5. Vocabulary list/deck/bulk-add/review
6. Pomodoro
7. Weekly report
8. More/settings
9. Onboarding
10. Chat screen
11. AI settings extension
12. Empty states

## Per-screen loop
For every screen:
1. Build.
2. `adb install` the current debug APK.
3. Navigate to the screen with stable sample data.
4. Capture a screenshot.
5. Compare side-by-side against the corresponding mockup reference.
6. Fix the largest visual mismatch.
7. Repeat for at most **3 rounds**.
8. Commit the screen when the acceptance criteria pass.

Do not change business logic to match the screenshot. If the screenshot exposes an existing state that cannot be represented, fix the shared UI contract rather than adding a one-off.

## Performance
- Target 60fps.
- No blur or glassmorphism.
- <= 2 shadow layers globally.
- No expensive work inside animated surfaces.
- Canvas rings/marks must be lightweight.
- Use `LazyColumn` / `LazyVerticalGrid` where lists can grow.
- Respect Android animator duration scale / reduced motion.

## Accessibility / localization verification
- Run a palette unit test that calculates relative luminance and requires WCAG AA for text pairs.
- Verify Persian + RTL content with `layoutDirection = LayoutDirection.Rtl`.
- Verify Persian digits in every UI number.
- Verify Jalali dates and Persian month/day names.
- Verify fontScale at **130%** without clipped primary controls.
- Ensure every interactive target is >= 48dp.
- Back arrows point right; FAB is bottom-left; Saturday is rightmost; progress fills right-to-left.

## Data safety
Before migration on the owner's real device:
1. Export/backup the real Room database and confirm the backup is readable.
2. Apply the visual update.
3. Re-open real data and verify courses/tasks/vocab/habits.
4. Make another backup after validation.
5. Never ship a visual migration that silently alters user data.

## Acceptance criteria
- Every inventory screen exists and matches the corresponding reference mockup in light and dark themes.
- Today has one focal point and <= ~7 first-glance information groups.
- No generic dashboard/card-stack feel.
- Vazirmatn only; Persian digits; Jalali.
- RTL is correct in layout, arrows, gestures, week ordering, and progress.
- All text pairs pass WCAG AA tests.
- Touch targets >= 48dp.
- No blur, no 3D, no parallax, <=2 shadow layers.
- Animations are 120–350ms and emotionally quiet/tactile.
- Empty states use the provided SVG language.
- The debug/component gallery reflects the final tokens and all required component states.

## Reference evidence
- Android Material 3 / Compose: https://developer.android.com/develop/ui/compose/designsystems/material3
- Compose Material 3 release notes: https://developer.android.com/jetpack/androidx/releases/compose-material3
- Vazirmatn: https://github.com/rastikerdar/vazirmatn
