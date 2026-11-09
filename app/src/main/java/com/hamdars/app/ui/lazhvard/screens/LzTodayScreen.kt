package com.hamdars.app.ui.lazhvard.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.chelleh.ChellehFormat
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.ui.lazhvard.kit.LzCheck
import com.hamdars.app.ui.lazhvard.kit.LzEmpty
import com.hamdars.app.ui.lazhvard.kit.LzHairline
import com.hamdars.app.ui.lazhvard.kit.LzIconButton
import com.hamdars.app.ui.lazhvard.kit.LzMedallion
import com.hamdars.app.ui.lazhvard.kit.LzRow
import com.hamdars.app.ui.lazhvard.kit.LzSectionTitle
import com.hamdars.app.ui.lazhvard.kit.LzSheet
import com.hamdars.app.ui.lazhvard.kit.LzSkeleton
import com.hamdars.app.ui.lazhvard.kit.LzTextButton
import com.hamdars.app.ui.lazhvard.kit.LzThreadItem
import com.hamdars.app.ui.lazhvard.kit.LzTonalButton
import com.hamdars.app.ui.lazhvard.kit.ThreadState
import com.hamdars.app.ui.lazhvard.theme.MinTarget
import com.hamdars.app.ui.lazhvard.theme.Space
import com.hamdars.app.ui.lazhvard.theme.lz
import com.hamdars.app.ui.screens.TaskFormDialog
import com.hamdars.app.ui.screens.TodayViewModel
import com.hamdars.app.ui.screens.ai.QuickAddBar
import com.hamdars.app.ui.screens.ai.QuickAddViewModel

private fun courseColor(hex: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()

/**
 * «امروز» — the day as a time thread. All data and actions come from the
 * unchanged [TodayViewModel]; this file is presentation only.
 *
 * RTL checks: thread gutter on the start (right) edge ✔; week strip reads
 * Saturday→Friday right-to-left ✔; FAB sits on the end (left) edge ✔; no
 * physical Left/Right or TextAlign anywhere ✔.
 */
@Composable
fun LzTodayScreen(
    onOpenGrowth: (Long) -> Unit = {},
    onOpenTimetable: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenHabits: () -> Unit = {},
    onOpenVocabDeck: (Long) -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val growth by viewModel.growth.collectAsState()
    val growthMsg by viewModel.growthMsg.collectAsState()
    val courses by viewModel.courses.collectAsState()
    val briefing by viewModel.briefing.collectAsState()
    val vocabQueues by viewModel.vocabQueues.collectAsState()
    val quickVm: QuickAddViewModel = hiltViewModel()

    var showTaskForm by remember { mutableStateOf(false) }
    var showQuickAdd by remember { mutableStateOf(false) }
    var showVocabPicker by remember { mutableStateOf(false) }
    var planning by remember { mutableStateOf(false) }
    var chunkSheet by remember { mutableStateOf<TodayViewModel.Item?>(null) }
    var quickPrefill by remember {
        mutableStateOf<com.hamdars.app.ai.parse.TaskDraftResult.Parsed?>(null)
    }

    // "Now" comes from AppClock only (AGENTS.md invariant).
    val nowMinute = remember(state) {
        val n = viewModel.appClock.now()
        n.hour * 60 + n.minute
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showQuickAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("افزودن تسک") },
            )
        },
    ) { pad ->
        if (state.dateText.isEmpty()) {
            TodaySkeleton(Modifier.padding(pad))
            return@Scaffold
        }

        val chunkItems = state.items.filter { it.chunkId != null }
        val total = chunkItems.size + state.habits.size
        val doneCount = chunkItems.count { it.chunkDone } + state.habits.count { it.second }
        val progress = if (total == 0) 0f else doneCount.toFloat() / total

        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
        ) {
            item(key = "header") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.S4).padding(top = Space.S5),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.greeting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            state.dateText,
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    LzMedallion(progress = progress, size = 72.dp) {
                        if (total > 0) {
                            Text(
                                "${PersianDigits.num(doneCount)}/${PersianDigits.num(total)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Space.S3))
                WeekStrip(state.week, onOpenTimetable)
            }

            if (briefing.lines.isNotEmpty()) {
                item(key = "briefing") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.S4, vertical = Space.S3),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(Modifier.padding(Space.S4), verticalArrangement = Arrangement.spacedBy(Space.S1)) {
                            Text("خلاصه امروز", style = MaterialTheme.typography.titleSmall)
                            briefing.lines.forEach { line ->
                                Text(
                                    line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "plan") {
                Column(Modifier.padding(horizontal = Space.S4, vertical = Space.S2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                        LzTonalButton(
                            "برنامه امروز",
                            onClick = { planning = true; viewModel.generateDailyPlan() },
                            modifier = Modifier.weight(1f),
                        )
                        LzTonalButton(
                            "برنامه هفتگی",
                            onClick = { planning = true; viewModel.generateWeeklyPlan() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (planning) {
                        LaunchedEffect(state.planMessage) {
                            if (state.planMessage != null) planning = false
                        }
                        if (state.planMessage == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = Space.S2))
                        }
                    }
                    state.planMessage?.let {
                        Text(
                            it,
                            modifier = Modifier.padding(top = Space.S2),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (state.atRiskCount > 0) {
                        Text(
                            "هشدار: ${PersianDigits.num(state.atRiskCount)} بلاک بعد از مهلت تسک افتاده",
                            modifier = Modifier.padding(top = Space.S2),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            state.hero?.let { hero ->
                item(key = "next") {
                    LzSectionTitle("بعدی")
                    LzRow(
                        title = hero.title,
                        supporting = listOf(hero.subtitle, hero.chipText).filter { it.isNotBlank() }
                            .joinToString(" · "),
                        leading = {
                            Text(
                                hero.timeText,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailing = if (hero.overdue) {
                            { Text("دوری", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error) }
                        } else null,
                        onClick = { if (hero.toTimetable) onOpenTimetable() else onOpenTasks() },
                    )
                }
            }

            item(key = "timelineTitle") {
                Row(
                    Modifier.fillMaxWidth().padding(end = Space.S2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { LzSectionTitle("امروز") }
                    LzTextButton("نمای روز", onOpenTimetable)
                }
            }
            if (state.items.isEmpty()) {
                item(key = "timelineEmpty") {
                    LzEmpty(
                        title = "امروز چیزی در برنامه نیست",
                        body = "یک تسک اضافه کن یا برنامه امروز را بچین.",
                        actionText = "افزودن تسک",
                        onAction = { showQuickAdd = true },
                    )
                }
            } else {
                itemsIndexed(
                    state.items,
                    key = { i, item -> "tl_${i}_${item.title}_${item.startMinute}" },
                ) { i, item ->
                    val threadState = when {
                        item.chunkDone -> ThreadState.Past
                        item.endMinute <= nowMinute -> ThreadState.Past
                        item.startMinute <= nowMinute -> ThreadState.Now
                        else -> ThreadState.Future
                    }
                    LzThreadItem(
                        state = threadState,
                        first = i == 0,
                        last = i == state.items.lastIndex,
                    ) {
                        TimelineEntry(item, onOpenChunk = { chunkSheet = item }, viewModel = viewModel)
                    }
                }
            }

            item(key = "deadlinesTitle") { LzSectionTitle("موعدهای نزدیک") }
            if (state.deadlines.isEmpty()) {
                item(key = "deadlinesEmpty") {
                    Text(
                        "تسکی با مهلت نداری.",
                        modifier = Modifier.padding(horizontal = Space.S4, vertical = Space.S2),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(state.deadlines, key = { _, d -> "dl_${d.task.id}" }) { _, d ->
                    LzRow(
                        title = d.task.title,
                        onClick = onOpenTasks,
                        trailing = {
                            Text(
                                d.countdown.text,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (d.countdown.overdue) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
            }

            item(key = "habitsTitle") { LzSectionTitle("عادت امروز") }
            if (state.habits.isEmpty()) {
                item(key = "habitsEmpty") {
                    LzRow(
                        title = "هنوز عادتی نساخته\u200cای",
                        supporting = "عادت‌های روزانه اینجا تیک می‌خورند.",
                        onClick = onOpenHabits,
                        trailing = { Text("ساخت عادت", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            } else {
                itemsIndexed(state.habits, key = { _, h -> "hb_${h.first.id}" }) { _, (habit, checked) ->
                    LzRow(
                        title = habit.name,
                        leading = {
                            LzCheck(checked, { viewModel.toggleHabit(habit, it) }, habit.name)
                        },
                    )
                }
            }

            if (growth.isNotEmpty()) {
                item(key = "growthTitle") { LzSectionTitle("چله") }
                itemsIndexed(growth, key = { _, g -> "gr_${g.habit.id}" }) { _, g ->
                    GrowthEntry(g, onOpen = { onOpenGrowth(g.habit.id) }, onBite = { viewModel.checkGrowthSmall(g.habit.id) })
                }
                growthMsg?.let { msg ->
                    item(key = "growthMsg") {
                        Text(
                            msg,
                            modifier = Modifier.padding(horizontal = Space.S4, vertical = Space.S2),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.startsWith("ثبت شد")) MaterialTheme.lz.done else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (vocabQueues.isNotEmpty()) {
                val totalCards = vocabQueues.sumOf { it.dueCount + it.newCount }
                item(key = "vocab") {
                    LzSectionTitle("مرور لغت")
                    LzRow(
                        title = "مرور لغت",
                        supporting = "${PersianDigits.num(totalCards)} کارت",
                        onClick = {
                            if (vocabQueues.size == 1) onOpenVocabDeck(vocabQueues.first().deck.id)
                            else showVocabPicker = true
                        },
                        trailing = { Text("مرور", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
        }
    }

    chunkSheet?.let { item ->
        ChunkSheet(item = item, viewModel = viewModel, onDismiss = { chunkSheet = null })
    }

    if (showVocabPicker) {
        LzSheet(title = "مرور لغت", onDismiss = { showVocabPicker = false }, dismissText = "بستن") {
            vocabQueues.forEach { q ->
                LzRow(
                    title = q.deck.name,
                    supporting = "${PersianDigits.num(q.dueCount + q.newCount)} کارت",
                    onClick = { showVocabPicker = false; onOpenVocabDeck(q.deck.id) },
                )
            }
        }
    }

    if (showQuickAdd) {
        LzSheet(
            title = "ثبت سریع تسک",
            onDismiss = { showQuickAdd = false },
            confirmText = "فرم دستی",
            onConfirm = { showQuickAdd = false; showTaskForm = true },
            dismissText = "بستن",
        ) {
            Text(
                "جمله\u200cات رو بنویس؛ تفکیک فارسی همین\u200cجا و بدون اینترنت انجام می\u200cشود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            QuickAddBar(
                courses = courses,
                vm = quickVm,
                onConfirm = { parsed ->
                    quickPrefill = parsed
                    showQuickAdd = false
                    showTaskForm = true
                },
            )
        }
    }

    if (showTaskForm) {
        TaskFormDialog(
            existing = null,
            courses = courses,
            clock = viewModel.appClock,
            prefillTitle = quickPrefill?.title,
            prefillType = quickPrefill?.type?.name,
            prefillDueAt = quickPrefill?.dueAt?.toString(),
            prefillPriority = quickPrefill?.priority?.name,
            prefillCourseName = quickPrefill?.courseName,
            prefillEstimate = quickPrefill?.estimateMinutes,
            prefillNotes = quickPrefill?.notes,
            onDismiss = { showTaskForm = false; quickPrefill = null },
            onSave = { viewModel.saveTask(it); showTaskForm = false; quickPrefill = null },
        )
    }
}

@Composable
private fun TodaySkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(Space.S4), verticalArrangement = Arrangement.spacedBy(Space.S3)) {
        LzSkeleton(Modifier.fillMaxWidth(0.6f).height(36.dp))
        LzSkeleton(Modifier.fillMaxWidth().height(48.dp))
        repeat(4) { LzSkeleton(Modifier.fillMaxWidth().height(56.dp)) }
    }
}

/** Saturday-first week; today is the filled circle. Tap any day → day view. */
@Composable
private fun WeekStrip(week: List<TodayViewModel.WeekDayUi>, onDayClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.S2)) {
        week.forEach { d ->
            Column(
                Modifier.weight(1f).heightIn(min = MinTarget).clickable(onClick = onDayClick).padding(vertical = Space.S1),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(d.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (d.isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        d.dayText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (d.isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineEntry(
    item: TodayViewModel.Item,
    onOpenChunk: () -> Unit,
    viewModel: TodayViewModel,
) {
    val dot = courseColor(item.colorHex)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MinTarget)
            .then(if (item.chunkId != null) Modifier.clickable(onClick = onOpenChunk) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.S2),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.chunkDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.chunkDone) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.chunkAtRisk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val id = item.chunkId
        if (id != null) {
            LzCheck(
                checked = item.chunkDone,
                onCheckedChange = { if (it) viewModel.chunkDone(id) },
                description = "انجام شد: ${item.title}",
            )
        }
    }
}

@Composable
private fun GrowthEntry(g: TodayViewModel.GrowthRow, onOpen: () -> Unit, onBite: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = MinTarget + Space.S1)
                .clickable(onClick = onOpen)
                .padding(horizontal = Space.S4, vertical = Space.S2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.S3),
        ) {
            Text(g.habit.emoji, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f)) {
                Text(g.habit.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    "چله ${PersianDigits.num(g.number)} • روز ${PersianDigits.num(g.day)} از ۴۰" +
                        " • ${ChellehFormat.biteValue(g.habit, g.small)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (g.lazyResult) {
                    is ChellehEngine.RolloverResult.Failed -> Text(
                        "این چله طبق ارزیابی ناتمام مونده — برای شروع دور بعدی بازش کن",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    is ChellehEngine.RolloverResult.Completed -> Text(
                        "این چله تکمیل شده — برای شروع چله بعدی بازش کن",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.lz.done,
                    )
                    else -> {}
                }
            }
            LzIconButton(Icons.Default.Add, "ثبت لقمه", onBite)
        }
        LzHairline(Modifier.padding(horizontal = Space.S4))
    }
}

/** Plan-chunk actions (§5): done / skip / pin / shift ±۱۵ / resize ±۱۵ / delete. */
@Composable
private fun ChunkSheet(
    item: TodayViewModel.Item,
    viewModel: TodayViewModel,
    onDismiss: () -> Unit,
) {
    val id = item.chunkId ?: run { onDismiss(); return }
    val duration = item.endMinute - item.startMinute
    LzSheet(title = item.title, onDismiss = onDismiss, dismissText = "بستن") {
        if (!item.chunkDone) {
            LzRow("انجام شد", onClick = { viewModel.chunkDone(id); onDismiss() })
            LzRow("رد کردن", onClick = { viewModel.chunkSkipped(id); onDismiss() })
        }
        LzRow(
            if (item.chunkPinned) "برداشتن سنجاق" else "سنجاق کردن",
            onClick = { viewModel.togglePin(id, !item.chunkPinned); onDismiss() },
        )
        LzRow(
            title = "زمان شروع",
            supporting = "۱۵ دقیقه جابه\u200cجا کن",
            trailing = {
                Row {
                    LzIconButton(Icons.Default.Remove, "۱۵ دقیقه زودتر", {
                        viewModel.moveChunk(id, (item.startMinute - 15).coerceAtLeast(0)); onDismiss()
                    })
                    LzIconButton(Icons.Default.Add, "۱۵ دقیقه دیرتر", {
                        viewModel.moveChunk(id, (item.startMinute + 15).coerceAtMost(23 * 60 + 45)); onDismiss()
                    })
                }
            },
        )
        LzRow(
            title = "مدت",
            supporting = "${PersianDigits.num(duration)} دقیقه",
            trailing = {
                Row {
                    LzIconButton(Icons.Default.Remove, "۱۵ دقیقه کوتاه\u200cتر", {
                        viewModel.resizeChunk(id, (duration - 15).coerceAtLeast(15)); onDismiss()
                    })
                    LzIconButton(Icons.Default.Add, "۱۵ دقیقه بلندتر", {
                        viewModel.resizeChunk(id, (duration + 15).coerceAtMost(480)); onDismiss()
                    })
                }
            },
        )
        LzRow("حذف", onClick = { viewModel.deleteChunk(id); onDismiss() }, divider = false)
    }
}
