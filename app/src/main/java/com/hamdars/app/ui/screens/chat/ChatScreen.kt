package com.hamdars.app.ui.screens.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamdars.app.ai.agent.AiNavigationEffect
import com.hamdars.app.ai.chat.ChatAvailability
import com.hamdars.app.ai.chat.ChatFormat
import com.hamdars.app.ai.chat.ChatMessage
import com.hamdars.app.ai.chat.ChatReason
import com.hamdars.app.ai.chat.ChatViewModel
import com.hamdars.app.ui.kit.ham.HamMarginRule
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing
import com.google.gson.JsonObject

/**
 * «گفتگو با همیار» — built against mockup `18-chat.html`.
 *
 * The mockup is the ground truth here (the design-phase-3 lesson: a screen that
 * looks plausible but diverges from its reference is the failure mode), so the
 * numbers below are the mockup's CSS read across, not chosen.
 *
 * ## What the reference decided, and why it matters
 *
 * - **The proposal is inline, not a dialog.** `.action-card` sits inside
 *   `.chat-list`, between two bubbles. The user needs to see what they said, what
 *   came back and what is about to happen *together*; a dialog covers all three.
 * - **Three buttons in a 3-column grid**: «انجام بده» (primary), «ویرایش» (tonal),
 *   «بی‌خیال» (text). In a forced-RTL grid the first cell is the **rightmost**, so
 *   the primary action is FIRST in reading order. That is the opposite of
 *   REBUILD §4.6's "primary action LAST in RTL rows", and it is deliberate: §4.6's
 *   rule is about a row you *scan* (nav, lists), while an action card is a
 *   three-button control group the user reaches for. Recorded in
 *   `docs/design/DECISIONS.md` §9, and §4.6 was amended to match.
 * - **LOCAL mode removes the input entirely** and shows a `wifi_off` note with a
 *   link to AI settings. Not a disabled input: a disabled one still looks like
 *   the app is broken. The mockup's second variant is exactly this state.
 * - **A thinking indicator**, not a spinner in the corner: «در حال پاسخ‌گویی…»
 *   with three dots, inline in the thread.
 *
 * ## RTL elements checked
 *
 * 1. **User bubble on the RIGHT, AI bubble on the LEFT.** The mockup does this
 *    with `margin-right:0; margin-left:auto` on `.bubble.user` — i.e. in an RTL
 *    document the user's own words sit at the *start*. I used `alignSelf` in a
 *    full-width `Row` rather than auto-margins, because auto-margins under a
 *    forced `LayoutDirection` are exactly what mirrored Today's margin rule in
 *    design phase 3.
 * 2. **Action-card button order** — see above; the grid is the reference.
 * 3. **Bubble corner radii** follow the mockup: the user's is squared at the
 *    top-**right** (`border-top-right-radius:6px`), the AI's at the top-**left**.
 *    These are corner-specific, not `AutoMirrored` icons, so they are written as
 *    start/end corners to stay correct if the direction ever flips.
 * 4. **Only the genuinely directional glyph is `AutoMirrored`.** The back arrow
 *    is `Icons.AutoMirrored.Filled.ArrowBack`, because an arrow's *meaning*
 *    depends on the direction you came from. The send glyph is the plain
 *    `Icons.Filled.ArrowUpward`, because an up-arrow is symmetric and mirroring
 *    it would be cargo-culting the rule — the mockup draws `arrow_upward`, which
 *    is direction-agnostic. Marking a symmetric icon `AutoMirrored` looks
 *    rigorous and is noise.
 * 5. **start/end padding only** — no absolute `left`/`right` and no
 *    `Alignment.CenterEnd` anywhere in this file.
 * 6. **Margin rule** — [HamMargin], whose ticks are declared as height fractions,
 *    so they cannot be mirrored by a direction change.
 */
/**
 * The stateful shell. Kept deliberately thin so [ChatContent] can be rendered
 * from a preview with seeded data and compared against mockup 18-chat without a
 * DI graph — and without flipping the owner into REMOTE mode, which would mean
 * accepting their remote-AI consent.
 */
@Composable
fun ChatScreen(
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onNavigate: (AiNavigationEffect) -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val availability by viewModel.availability.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val editRequest by viewModel.editRequests.collectAsStateWithLifecycle()

    // «ویرایش» hands the proposal to the existing task form, prefilled.
    LaunchedEffect(editRequest) {
        val proposal = editRequest ?: return@LaunchedEffect
        viewModel.consumeEdit()
        onNavigate(AiNavigationEffect.OpenTaskForm(null, prefillOf(proposal)))
    }

    ChatContent(
        messages = messages,
        availability = availability,
        busy = busy,
        onSend = viewModel::send,
        onAccept = viewModel::accept,
        onEdit = viewModel::edit,
        onDecline = viewModel::decline,
        onBack = onBack,
        onOpenAiSettings = onOpenAiSettings,
    )
}

/** The screen itself: everything the mockup draws, and nothing else. */
@Composable
fun ChatContent(
    messages: List<ChatMessage>,
    availability: ChatAvailability,
    busy: Boolean,
    onSend: (String) -> Unit,
    onAccept: (ChatMessage.Proposal) -> Unit,
    onEdit: (ChatMessage.Proposal) -> Unit,
    onDecline: (ChatMessage.Proposal) -> Unit,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    val listState = rememberLazyListState()
    val available = availability is ChatAvailability.Available

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HamMarginRule(ticks = listOf(0.22f, 0.46f, 0.78f))

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.S5)
                .padding(top = Spacing.S5, bottom = INPUT_RESERVE),
        ) {
            ChatHeader(available = available, onBack = onBack)

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.S2),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = Spacing.S2,
                    bottom = Spacing.S3,
                ),
            ) {
                items(messages, key = { it.id }) { message ->
                    when (message) {
                        is ChatMessage.Said -> Bubble(message)
                        is ChatMessage.Proposal -> ActionCard(
                            message = message,
                            busy = busy,
                            onAccept = { onAccept(message) },
                            onEdit = { onEdit(message) },
                            onDecline = { onDecline(message) },
                        )
                        ChatMessage.Thinking -> ThinkingRow()
                        is ChatMessage.Failed -> FailedRow(message)
                    }
                }
            }
        }

        if (available) {
            ChatInput(
                busy = busy,
                onSend = onSend,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = Spacing.S4, vertical = Spacing.S3)
                    .navigationBarsPadding()
                    .imePadding(),
            )
        } else {
            LocalNote(
                reason = (availability as? ChatAvailability.Unavailable)?.reason,
                onOpenAiSettings = onOpenAiSettings,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = Spacing.S4, vertical = Spacing.S3)
                    .navigationBarsPadding()
                    .imePadding(),
            )
        }
    }
}

/** Room for the floating input card; the mockup's `padding-bottom: 138px`. */
private val INPUT_RESERVE = 138.dp

// ---- header ---------------------------------------------------------------

@Composable
private fun ChatHeader(available: Boolean, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.S3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "گفتگو با همیار",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            Text(
                if (available) "همراه برنامه‌ریزی امروز" else "در حال استفاده از حالت محلی",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // RTL element 4: AutoMirrored, so the arrow points the way the user came
        // from. Reuses the app's existing RouteBackButton glyph set.
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "بازگشت",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusChip(available)
    }
}

@Composable
private fun StatusChip(available: Boolean) {
    if (available) {
        Chip(
            label = "سرور",
            icon = { Icon(Icons.Filled.CloudDone, null, Modifier.size(14.dp)) },
            emphasised = true,
        )
    } else {
        Chip(
            label = "روی دستگاه",
            icon = { Icon(Icons.Filled.PhoneAndroid, null, Modifier.size(14.dp)) },
            emphasised = false,
        )
    }
}

@Composable
private fun Chip(
    label: String,
    emphasised: Boolean,
    icon: @Composable (() -> Unit)? = null,
) {
    Surface(
        shape = CircleShape,
        color = if (emphasised) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (emphasised) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.S2, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            icon?.invoke()
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                // Mockup `.chip { white-space: nowrap }`. Without this, «روی سرور»
                // wrapped onto two lines at fontScale 130% and the pill grew into
                // an oval — a mode chip whose height changes with the system font
                // size is a layout jump on a control the user reads at a glance.
                // Found in the 130% sweep, not by eye at the default scale.
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

// ---- bubbles --------------------------------------------------------------

@Composable
private fun Bubble(message: ChatMessage.Said) {
    // RTL element 1: the user's words at the START (right), the assistant's at the
    // end (left). Expressed as row alignment, not auto-margins.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.Start else Arrangement.End) {
        Surface(
            color = if (message.fromUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = if (message.fromUser) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            // The 6dp tail is on TOP, at the bubble's own side: the mockup's
            // `.bubble.user { border-top-right-radius: 6px }` and
            // `.bubble.ai { border-top-left-radius: 6px }`. The shipped chat had it
            // on the BOTTOM, which reads as a speech tail pointing at the next
            // message rather than back at its author. Expressed with
            // topStart/topEnd so it follows the bubble's own side automatically —
            // writing the same corner twice for both roles is the bug this shape
            // of expression prevents.
            shape = RoundedCornerShape(
                topStart = if (message.fromUser) 6.dp else 16.dp,
                topEnd = if (message.fromUser) 16.dp else 6.dp,
                bottomStart = 16.dp,
                bottomEnd = 16.dp,
            ),
            modifier = Modifier
                // Mockup `.bubble { max-width: 82% }`. A percentage rather than a
                // fixed dp so it tracks whatever width the column gets.
                .fillMaxWidth(0.82f)
                .then(
                    if (!message.fromUser) {
                        Modifier.border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            // Same shape as the Surface above, so the 1dp border
                            // traces the tail too. Kept in step with it on purpose:
                            // two copies of a radius that disagree is a bug that
                            // only shows on one bubble colour.
                            shape = RoundedCornerShape(
                                topStart = if (message.fromUser) 6.dp else 16.dp,
                                topEnd = if (message.fromUser) 16.dp else 6.dp,
                                bottomStart = 16.dp,
                                bottomEnd = 16.dp,
                            ),
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        // Mockup `.bubble .txt { line-height: 1.8 }`. Persian
                        // descenders and the ZWNJ-bearing words in this app need
                        // the air, and DESIGN_SPEC §3 sets 1.6 as a floor, not a
                        // target.
                        lineHeight = 25.sp,
                    ),
                )
                Text(
                    message.stamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

// ---- the action card ------------------------------------------------------

@Composable
private fun ActionCard(
    message: ChatMessage.Proposal,
    busy: Boolean,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onDecline: () -> Unit,
) {
    val pending = message.state == ChatMessage.Proposal.State.Pending
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Radius.Card),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                shape = RoundedCornerShape(Radius.Card),
            ),
    ) {
        Column(Modifier.padding(Spacing.S4)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.EditCalendar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(Spacing.S2))
                Text(
                    ChatFormat.decidedTitle(message.state),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(Spacing.S2))
            Text(
                message.what,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            )
            if (message.chips.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.S2))
                ParsedChips(message.chips)
            }
            if (pending) {
                Spacer(Modifier.height(Spacing.S3))
                // RTL element 2: a 3-column grid, so «انجام بده» is the
                // RIGHTMOST cell — first in reading order, per the mockup.
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActionButton("انجام بده", ActionStyle.Primary, Modifier.weight(1f), busy, onAccept)
                    ActionButton("ویرایش", ActionStyle.Tonal, Modifier.weight(1f), busy, onEdit)
                    ActionButton("بی‌خیال", ActionStyle.Text, Modifier.weight(1f), busy, onDecline)
                }
            }
        }
    }
}

private enum class ActionStyle { Primary, Tonal, Text }

@Composable
private fun ActionButton(
    label: String,
    style: ActionStyle,
    modifier: Modifier,
    busy: Boolean,
    onClick: () -> Unit,
) {
    val colors = when (style) {
        ActionStyle.Primary -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        ActionStyle.Tonal -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ActionStyle.Text -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurfaceVariant
    }
    androidx.compose.material3.Button(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(Radius.Input),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = colors.first,
            contentColor = colors.second,
        ),
        border = null,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        modifier = modifier.height(48.dp),
    // 48dp, not 44dp: DESIGN_SPEC §9 sets "Default: 48dp min height" and §11 requires
    // every interactive target to be >= 48dp, and the component gallery's `.btn` is
    // `height:48px`. 44dp was below all three by 4dp — small enough that nobody
    // notices by eye and large enough that the target is genuinely undersized for a
    // confirmation, which is the one button a user must not miss. Found in the
    // design-package audit's gallery comparison (B-brief-3).
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ParsedChips(chips: List<Pair<String, String>>) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        chips.forEach { (label, value) ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(
                    "$label: $value",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = Spacing.S2, vertical = 6.dp),
                )
            }
        }
    }
}


// ---- thinking / failure ---------------------------------------------------

@Composable
private fun ThinkingRow() {
    val transition = rememberInfiniteTransition(label = "dots")
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
    ) {
        Text(
            "در حال پاسخ‌گویی…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The mockup's three dots fade in sequence, not blink together.
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 600, delayMillis = index * 200),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot$index",
            )
            Box(
                Modifier
                    .size(5.dp)
                    .alpha(alpha)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
    }
}

@Composable
private fun FailedRow(message: ChatMessage.Failed) {
    Text(
        message.text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.End,
    )
}

// ---- input / local note ---------------------------------------------------

@Composable
private fun ChatInput(
    busy: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf("") }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(20.dp),
            )
            .padding(Spacing.S2),
        shadowElevation = 6.dp,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "حالت گفتگو",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 3.dp),
                )
                Chip(label = "روی سرور", emphasised = true, icon = null)
            }
            Spacer(Modifier.height(Spacing.S1))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                TextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_INPUT) },
                    placeholder = {
                        Text(
                            "پیامت را برای همیار بنویس…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(Radius.Input),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (text.isNotBlank() && !busy) {
                                onSend(text)
                                text = ""
                            }
                        },
                    ),
                    modifier = Modifier.weight(1f),
                )
                // 48dp target, AutoMirrored glyph.
                androidx.compose.material3.FilledIconButton(
                    onClick = {
                        if (text.isNotBlank() && !busy) {
                            onSend(text)
                            text = ""
                        }
                    },
                    enabled = text.isNotBlank() && !busy,
                    colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.Filled.ArrowUpward,
                        contentDescription = "ارسال",
                    )
                }
            }
        }
    }
}

private const val MAX_INPUT = 500

@Composable
private fun LocalNote(
    reason: ChatReason?,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(Spacing.S2),
        shadowElevation = 6.dp,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "حالت گفتگو",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 3.dp),
                )
                Chip(label = "روی دستگاه", emphasised = false, icon = null)
            }
            Spacer(Modifier.height(Spacing.S1))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.S2, vertical = 6.dp),
                // Top, not CenterVertically: when the note wraps to two lines,
                // centring floats the icon into the gap between them and it reads
                // as belonging to neither line.
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    ChatFormat.localNoteText(reason),
                    // Mockup `.local-note{font-size:11.5px}`. At bodySmall/12sp
                    // plus a 13sp link the note wrapped to two lines, where the
                    // mockup fits it on one — the link is what costs the width.
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onOpenAiSettings,
                    modifier = Modifier.padding(top = 0.dp),
                ) {
                    Text(
                        "تنظیمات هوش مصنوعی",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}


/** The proposal's params, as the task form's prefill. */
private fun prefillOf(proposal: ChatMessage.Proposal): JsonObject = proposal.action.params.deepCopy()
