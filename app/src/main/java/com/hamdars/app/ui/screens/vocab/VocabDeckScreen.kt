package com.hamdars.app.ui.screens.vocab

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.srs.BulkParser
import com.hamdars.app.core.srs.Sm2Scheduler
import com.hamdars.app.core.srs.SrsState
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.VocabCard
import com.hamdars.app.data.db.VocabDeck
import com.hamdars.app.service.VocabService
import com.hamdars.app.ui.kit.ham.HamButton
import com.hamdars.app.ui.kit.ham.HamButtonVariant
import com.hamdars.app.ui.kit.ham.HamCard
import com.hamdars.app.ui.kit.ham.HamChip
import com.hamdars.app.ui.kit.ham.HamInput
import com.hamdars.app.ui.kit.ham.HamSheet
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Deck page (G1 — the one part of SPEC A V2 that D4 never built: `onOpenDeck`
 * used to jump straight into the review session, so there was nowhere to add,
 * search, suspend or bulk-paste a card).
 *
 * Everything here is a read or a [VocabService] call — the service stays the
 * only writer. Counters come from COUNT queries so a 10k-card deck stays cheap;
 * the list is one LazyColumn (header, counters, search and rows all scroll as
 * a single list, which also keeps it at 60fps for V4.5).
 *
 * «شروع مرور» is the primary action here; the deck list keeps its own
 * one-tap direct-review button as the fast daily path.
 */
@HiltViewModel
class VocabDeckViewModel @Inject constructor(
    private val vocab: VocabService,
    private val courseDao: CourseDao,
    private val habitDao: HabitDao,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appCtx: android.content.Context,
) : ViewModel() {

    data class Ui(
        val deck: VocabDeck? = null,
        val counters: VocabService.DeckCounters = VocabService.DeckCounters(0, 0, 0),
        val cards: List<VocabCard> = emptyList(),
        val totalCards: Int = 0,
        val queueSize: Int = 0,
        val stats: VocabService.DeckStats? = null,
        val query: String = "",
        val courses: List<Course> = emptyList(),
        val habits: List<Habit> = emptyList(),
        val msg: String? = null,
        val loading: Boolean = true,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui

    private var deckId: Long = 0

    fun load(id: Long) = viewModelScope.launch {
        deckId = id
        _ui.value = _ui.value.copy(loading = true)
        val deck = vocab.deckById(id)
        _ui.value = _ui.value.copy(
            deck = deck,
            counters = vocab.deckCounters(id),
            cards = vocab.cardsInDeck(id),
            totalCards = vocab.cardCount(id),
            queueSize = vocab.queueFor(id).size,
            stats = runCatching { vocab.deckStats(id) }.getOrNull(),
            courses = courseDao.allOrdered(),
            habits = habitDao.all(),
            loading = false,
        )
    }

    fun setQuery(q: String) {
        _ui.value = _ui.value.copy(query = q)
    }

    fun clearMsg() {
        _ui.value = _ui.value.copy(msg = null)
    }

    fun say(m: String) {
        _ui.value = _ui.value.copy(msg = m)
    }

    // ---- cards (VocabService is the only writer) ----

    fun addCard(front: String, back: String, example: String?, onDone: () -> Unit) =
        viewModelScope.launch {
            runCatching { vocab.addCard(deckId, front, back, example) }
                .onFailure { say(it.message ?: "افزودن کارت ناموفق بود") }
            load(deckId)
            onDone()
        }

    /** Bulk paste: parse -> single-transaction insert. Invalid lines are reported by number. */
    fun addBulk(text: String, onDone: () -> Unit) = viewModelScope.launch {
        val parsed = BulkParser.parse(text)
        if (parsed.valid.isEmpty()) {
            say("هیچ سطر معتبری پیدا نشد")
            onDone()
            return@launch
        }
        runCatching { vocab.addCards(deckId, parsed.valid) }
            .onSuccess { say("${PersianDigits.num(parsed.valid.size)} کارت اضافه شد") }
            .onFailure { say(it.message ?: "افزودن گروهی ناموفق بود") }
        load(deckId)
        onDone()
    }

    fun editCard(cardId: Long, front: String, back: String, example: String?) =
        viewModelScope.launch {
            runCatching { vocab.updateCardTexts(cardId, front, back, example) }
                .onFailure { say(it.message ?: "ویرایش ناموفق بود") }
            load(deckId)
        }

    fun setSuspended(cardId: Long, suspended: Boolean) = viewModelScope.launch {
        runCatching { vocab.setSuspended(cardId, suspended) }
            .onFailure { say(it.message ?: "تغییر وضعیت ناموفق بود") }
        load(deckId)
    }

    fun deleteCard(cardId: Long) = viewModelScope.launch {
        runCatching { vocab.deleteCard(cardId) }
            .onFailure { say(it.message ?: "حذف ناموفق بود") }
        load(deckId)
    }

    // ---- deck CSV (V4.3) ----

    /** Writes the deck word list to Downloads/HamDars, same path as the JSON backup. */
    fun exportCsv() = viewModelScope.launch {
        runCatching {
            val bytes = vocab.exportDeckCsv(deckId)
            val deckName = (_ui.value.deck?.name ?: "deck").replace(Regex("[^\\p{L}\\p{N}-]"), "-")
            val name = "vocab-$deckName-${vocab.today()}.csv"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HamDars")
                }
                val resolver = appCtx.contentResolver
                val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("insert failed")
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("write failed")
            } else {
                @Suppress("DEPRECATION")
                val dir = java.io.File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "HamDars",
                )
                dir.mkdirs()
                java.io.File(dir, name).writeBytes(bytes)
            }
            name
        }.onSuccess { say("ذخیره شد در دانلودها: HamDars/$it") }
            .onFailure { say("خطا در خروجی: ${it.message}") }
    }

    /** Reads a picked CSV and imports its valid rows in one transaction. */
    fun importCsv(uri: Uri) = viewModelScope.launch {
        runCatching {
            val bytes = appCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("فایل خوانده نشد")
            vocab.importDeckCsv(deckId, bytes)
        }.onSuccess { res ->
            val skipped = if (res.invalidLines.isEmpty()) {
                ""
            } else {
                " • ${PersianDigits.num(res.invalidLines.size)} سطر نامعتبر: " +
                    res.invalidLines.joinToString("، ") { PersianDigits.num(it) }
            }
            say("${PersianDigits.num(res.inserted)} کارت وارد شد$skipped")
            load(deckId)
        }.onFailure { say("خطا در ورودی: ${it.message}") }
    }

    // ---- deck settings ----

    fun saveDeck(
        name: String,
        dailyNewLimit: Int,
        dailyReviewLimit: Int,
        courseId: Long?,
        habitId: Long?,
        onDone: () -> Unit,
    ) = viewModelScope.launch {
        val deck = _ui.value.deck ?: return@launch
        runCatching {
            vocab.updateDeck(
                deck.copy(
                    name = name.trim(),
                    dailyNewLimit = dailyNewLimit,
                    dailyReviewLimit = dailyReviewLimit,
                    courseId = courseId,
                    habitId = habitId,
                ),
            )
        }.onFailure { say(it.message ?: "ذخیره تنظیمات ناموفق بود"); return@launch }
        load(deckId)
        onDone()
    }
}

/** The card's scheduler state, for the leech predicate. */
private fun VocabCard.srsState() =
    SrsState(ease = ease, intervalDays = intervalDays, reps = reps, lapses = lapses)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabDeckScreen(
    deckId: Long,
    onBack: () -> Unit = {},
    onStartReview: (Long) -> Unit = {},
    viewModel: VocabDeckViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var showBulk by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) viewModel.importCsv(uri)
    }
    var showSettings by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<VocabCard?>(null) }
    var deleting by remember { mutableStateOf<VocabCard?>(null) }

    LaunchedEffect(deckId) { viewModel.load(deckId) }

    val query = ui.query.trim()
    val visible = remember(ui.cards, query) {
        if (query.isEmpty()) ui.cards
        else {
            val q = query.lowercase()
            ui.cards.filter { card ->
                card.front.lowercase().contains(q) ||
                    card.back.lowercase().contains(q) ||
                    card.example?.lowercase()?.contains(q) == true
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                text = { Text("افزودن کارت") },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier
                .padding(pad)
                .fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = Spacing.S4, end = Spacing.S4, top = Spacing.S2, bottom = Spacing.S7,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.S2),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    com.hamdars.app.ui.screens.today.RouteBackButton(onBack)
                    Spacer(Modifier.width(Spacing.S2))
                    Text(
                        ui.deck?.name ?: "واژگان",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    HamButton(
                        label = "",
                        onClick = { showSettings = true },
                        variant = HamButtonVariant.Icon,
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "تنظیمات دسته")
                    }
                }
            }

            item { CountersRow(ui.counters) }

            item {
                Spacer(Modifier.height(Spacing.S1))
                HamButton(
                    label = if (ui.queueSize > 0) "شروع مرور" else "کارتی برای مرور نیست",
                    onClick = { onStartReview(deckId) },
                    enabled = ui.queueSize > 0,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.S1))
                HamButton(
                    label = "افزودن گروهی",
                    onClick = { showBulk = true },
                    variant = HamButtonVariant.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.S1))
                Row(Modifier.fillMaxWidth()) {
                    HamButton(
                        label = "خروجی CSV",
                        onClick = { viewModel.exportCsv() },
                        variant = HamButtonVariant.Text,
                        modifier = Modifier.weight(1f),
                    )
                    HamButton(
                        label = "ورودی CSV",
                        onClick = { csvPicker.launch("text/csv") },
                        variant = HamButtonVariant.Text,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            ui.stats?.let { stats ->
                item { StatsSection(stats) }
            }

            item {
                Spacer(Modifier.height(Spacing.S1))
                HamInput(
                    value = ui.query,
                    onValueChange = viewModel::setQuery,
                    label = "جستجو در کارت‌ها",
                    helper = "${PersianDigits.num(visible.size)} از ${PersianDigits.num(ui.totalCards)} کارت",
                )
            }

            if (visible.isEmpty()) {
                item {
                    Spacer(Modifier.height(Spacing.S5))
                    Text(
                        if (ui.totalCards == 0) {
                            "این دسته کارتی ندارد. اولین لغت را اضافه کن."
                        } else {
                            "برای «${query}» چیزی پیدا نشد."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                items(visible, key = { it.id }) { card ->
                    SwipeDeleteCardRow(
                        card = card,
                        onOpen = { editing = card },
                        onDelete = { deleting = card },
                        onSuspendToggle = { viewModel.setSuspended(card.id, !card.suspended) },
                    )
                }
            }

            ui.msg?.let { m ->
                item {
                    Text(m, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showAdd) {
        AddCardSheet(
            onDismiss = { showAdd = false },
            onSave = { front, back, example ->
                viewModel.addCard(front, back, example) { showAdd = false }
            },
        )
    }

    if (showBulk) {
        BulkAddSheet(
            onDismiss = { showBulk = false },
            onSave = { text ->
                viewModel.addBulk(text) { showBulk = false }
            },
        )
    }

    editing?.let { card ->
        EditCardSheet(
            card = card,
            onDismiss = { editing = null },
            onSave = { front, back, example ->
                viewModel.editCard(card.id, front, back, example)
                editing = null
            },
            onSuspendToggle = {
                viewModel.setSuspended(card.id, !card.suspended)
                editing = null
            },
            onDelete = {
                editing = null
                deleting = card
            },
        )
    }

    if (showSettings && ui.deck != null) {
        DeckSettingsSheet(
            deck = ui.deck!!,
            courses = ui.courses,
            habits = ui.habits,
            onDismiss = { showSettings = false },
            onSave = { name, newLimit, reviewLimit, courseId, habitId ->
                viewModel.saveDeck(name, newLimit, reviewLimit, courseId, habitId) { showSettings = false }
            },
        )
    }

    deleting?.let { card ->
        ConfirmDialog(
            title = "حذف کارت",
            message = "«${card.front}» حذف بشه؟",
            onConfirm = {
                viewModel.deleteCard(card.id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

/** «در انتظار امروز» / «جدید باقی‌مانده» / «مرورشده امروز». */
@Composable
private fun CountersRow(c: VocabService.DeckCounters) {
    HamCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(Spacing.S4),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Counter("در انتظار امروز", PersianDigits.num(c.dueToday), Modifier.weight(1f))
            Counter("جدید باقی‌مانده", PersianDigits.num(c.newRemaining), Modifier.weight(1f))
            Counter("مرورشده امروز", PersianDigits.num(c.reviewedToday), Modifier.weight(1f))
        }
    }
}

/**
 * «ماندگاری ۳۰ روزه» / «پیاپی» / the 7-day forecast. Retention is a share of the
 * deck, so an empty deck reads «—» rather than a misleading 0%.
 */
@Composable
private fun StatsSection(stats: VocabService.DeckStats) {
    HamCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.S4)) {
            Row(Modifier.fillMaxWidth()) {
                Counter(
                    "ماندگاری ۳۰ روزه",
                    // PersianDigits, not string interpolation: an Int interpolates
                    // to ASCII digits, which the rest of the app never shows.
                    stats.retentionPercent?.let { "${PersianDigits.num(it)}٪" } ?: "—",
                    Modifier.weight(1f),
                )
                Counter(
                    "روز پیاپی",
                    PersianDigits.num(stats.streakDays),
                    Modifier.weight(1f),
                )
                Counter(
                    "کارت",
                    PersianDigits.num(stats.deckSize),
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(Spacing.S3))
            Text("پیش‌بینی هفته", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(Spacing.S1))
            ForecastRow(stats.forecast)
        }
    }
}

/** Seven day columns; each shows its Jalali weekday and the count due. */
@Composable
private fun ForecastRow(forecast: List<VocabService.ForecastDay>) {
    val week = com.hamdars.app.core.time.JalaliDate.WEEKDAYS
    val today = remember(forecast) { forecast.firstOrNull()?.epochDay }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        forecast.forEach { day ->
            val dow = remember(day.epochDay) {
                com.hamdars.app.core.time.JalaliDate.iranDayOfWeek(
                    java.time.LocalDate.ofEpochDay(day.epochDay),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (day.epochDay == today) "امروز" else week[dow],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    PersianDigits.num(day.cards),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun Counter(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Card row: swipe deletes (destructive, so it confirms), tap opens the editor.
 * Suspension is toggled from the editor sheet and mirrored here as a label.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeDeleteCardRow(
    card: VocabCard,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onSuspendToggle: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) {
                onDelete()
                false // never actually dismiss: the list reloads from the DB
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = Spacing.S4),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "حذف کارت",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        HamCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.S4),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        card.front,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDirection = directionOf(card.front),
                        ),
                    )
                    Text(
                        card.back,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = directionOf(card.back),
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    card.example?.takeIf { it.isNotBlank() }?.let { ex ->
                        Text(
                            ex,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = directionOf(ex),
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                CardStateLabel(card, onSuspendToggle)
            }
        }
    }
}

/**
 * Row state labels: a suspended card offers a «معلق» toggle, a leech (lapses >=
 * [Sm2Scheduler.LEECH_LAPSES]) is badged with the same «نیاز به بازنویسی» wording
 * the end-of-session suggestion already uses, and everything else shows whether
 * it is new or already in the review pool. The predicate is the scheduler's —
 * the UI never re-derives the threshold.
 */
@Composable
private fun CardStateLabel(card: VocabCard, onSuspendToggle: () -> Unit) {
    if (card.suspended) {
        HamChip(label = "معلق", selected = true, onClick = onSuspendToggle)
        return
    }
    Column(horizontalAlignment = Alignment.End) {
        if (Sm2Scheduler.isLeech(card.srsState())) {
            Text(
                "نیاز به بازنویسی",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Text(
            if (card.dueEpochDay == null) "جدید" else "در مرور",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddCardSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit,
) {
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }
    var example by remember { mutableStateOf("") }
    var frontError by remember { mutableStateOf<String?>(null) }
    var backError by remember { mutableStateOf<String?>(null) }

    HamSheet(
        title = "کارت جدید",
        onDismiss = onDismiss,
        saveEnabled = front.isNotBlank() && back.isNotBlank(),
        onSave = {
            frontError = if (front.isBlank()) "روی کارت نمی‌تونه خالی باشه" else null
            backError = if (back.isBlank()) "پشت کارت نمی‌تونه خالی باشه" else null
            if (front.isNotBlank() && back.isNotBlank()) {
                onSave(front, back, example.takeIf { it.isNotBlank() })
            }
        },
    ) {
        HamInput(front, { front = it; frontError = null }, "روی کارت", error = frontError)
        Spacer(Modifier.height(Spacing.S2))
        HamInput(back, { back = it; backError = null }, "پشت کارت", error = backError)
        Spacer(Modifier.height(Spacing.S2))
        HamInput(
            value = example,
            onValueChange = { example = it },
            label = "مثال (اختیاری)",
            singleLine = false,
        )
        Spacer(Modifier.height(Spacing.S2))
    }
}

@Composable
private fun EditCardSheet(
    card: VocabCard,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit,
    onSuspendToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    var front by remember { mutableStateOf(card.front) }
    var back by remember { mutableStateOf(card.back) }
    var example by remember { mutableStateOf(card.example ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    HamSheet(
        title = "ویرایش کارت",
        onDismiss = onDismiss,
        saveEnabled = front.isNotBlank() && back.isNotBlank(),
        onSave = {
            error = when {
                front.isBlank() -> "روی کارت نمی‌تونه خالی باشه"
                back.isBlank() -> "پشت کارت نمی‌تونه خالی باشه"
                else -> null
            }
            if (error == null) onSave(front, back, example.takeIf { it.isNotBlank() })
        },
    ) {
        HamInput(front, { front = it; error = null }, "روی کارت", error = error)
        Spacer(Modifier.height(Spacing.S2))
        HamInput(back, { back = it; error = null }, "پشت کارت")
        Spacer(Modifier.height(Spacing.S2))
        HamInput(example, { example = it }, "مثال (اختیاری)", singleLine = false)
        Spacer(Modifier.height(Spacing.S3))
        HamButton(
            label = if (card.suspended) "فعال‌سازی در مرور" else "تعلیق از مرور",
            onClick = onSuspendToggle,
            variant = HamButtonVariant.Tonal,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.S2))
        HamButton(
            label = "حذف کارت",
            onClick = onDelete,
            variant = HamButtonVariant.Text,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.S2))
    }
}

/**
 * Bulk paste: one line per card, delimiter auto-detected by [BulkParser] (TAB,
 * `=`, `,`, `;`, `:`, spaced ` - `). The preview table shows what will be
 * inserted; lines that failed to parse are listed by their line number with the
 * parser's reason. Nothing is written until ذخیره, and then in one transaction.
 */
@Composable
private fun BulkAddSheet(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val parsed = remember(text) { BulkParser.parse(text) }
    val hasContent = text.isNotBlank()

    HamSheet(
        title = "افزودن گروهی",
        onDismiss = onDismiss,
        saveEnabled = parsed.valid.isNotEmpty(),
        saveLabel = if (parsed.valid.isEmpty()) {
            "ذخیره"
        } else {
            "ذخیره ${PersianDigits.num(parsed.valid.size)} کارت"
        },
        onSave = { onSave(text) },
    ) {
        HamInput(
            value = text,
            onValueChange = { text = it },
            label = "هر کارت در یک سطر: روی‌کارتTabپشت‌کارت",
            helper = "جداکننده خودکار: تب، = ، ویرگول ، ؛ ، : یا « - »",
            singleLine = false,
        )
        Spacer(Modifier.height(Spacing.S3))
        if (!hasContent) {
            Text(
                "مثال:\napple\tسیب\nbook = کتاب",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "${PersianDigits.num(parsed.valid.size)} کارت معتبر",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(Spacing.S1))
            parsed.valid.take(PREVIEW_ROWS).forEach { line ->
                PreviewRow(line.front, line.back)
            }
            if (parsed.valid.size > PREVIEW_ROWS) {
                Text(
                    "و ${PersianDigits.num(parsed.valid.size - PREVIEW_ROWS)} سطر دیگر",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (parsed.invalid.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.S2))
                Text(
                    "${PersianDigits.num(parsed.invalid.size)} سطر نامعتبر",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                parsed.invalid.entries.sortedBy { it.key }.forEach { (lineNo, reason) ->
                    Text(
                        "خط ${PersianDigits.num(lineNo)}: $reason",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.S2))
    }
}

private const val PREVIEW_ROWS = 8

@Composable
private fun PreviewRow(front: String, back: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.S1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            front,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = directionOf(front)),
            modifier = Modifier.weight(1f),
        )
        Text(
            back,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = directionOf(back)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DeckSettingsSheet(
    deck: VocabDeck,
    courses: List<Course>,
    habits: List<Habit>,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Long?, Long?) -> Unit,
) {
    var name by remember { mutableStateOf(deck.name) }
    var newLimit by remember { mutableStateOf(PersianDigits.num(deck.dailyNewLimit)) }
    var reviewLimit by remember { mutableStateOf(PersianDigits.num(deck.dailyReviewLimit)) }
    var courseId by remember { mutableStateOf(deck.courseId) }
    var habitId by remember { mutableStateOf(deck.habitId) }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedNew = PersianDigits.toLatin(newLimit).trim().toIntOrNull()
    val parsedReview = PersianDigits.toLatin(reviewLimit).trim().toIntOrNull()
    val valid = name.isNotBlank() && parsedNew != null && parsedNew > 0 &&
        parsedReview != null && parsedReview > 0

    HamSheet(
        title = "تنظیمات دسته",
        onDismiss = onDismiss,
        saveEnabled = valid,
        onSave = {
            error = when {
                name.isBlank() -> "نام دسته نمی‌تونه خالی باشه"
                parsedNew == null || parsedNew <= 0 -> "سقف کارت جدید باید بیشتر از صفر باشه"
                parsedReview == null || parsedReview <= 0 -> "سقف مرور باید بیشتر از صفر باشه"
                else -> null
            }
            if (error == null && parsedNew != null && parsedReview != null) {
                onSave(name, parsedNew, parsedReview, courseId, habitId)
            }
        },
    ) {
        HamInput(name, { name = it; error = null }, "نام دسته", error = error)
        Spacer(Modifier.height(Spacing.S2))
        HamInput(newLimit, { newLimit = it }, "سقف کارت جدید در روز")
        Spacer(Modifier.height(Spacing.S2))
        HamInput(reviewLimit, { reviewLimit = it }, "سقف مرور در روز")
        Spacer(Modifier.height(Spacing.S3))
        Text("درس", style = MaterialTheme.typography.titleSmall)
        Text(
            "برای اینکه زمان این مرور در گزارش هفتگی ثبت شود",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.S1))
        ChipPicker(
            options = listOf<Pair<Long?, String>>(null to "بدون درس") + courses.map { it.id to it.name },
            selected = courseId,
            onSelect = { courseId = it },
        )
        Spacer(Modifier.height(Spacing.S3))
        Text("عادت", style = MaterialTheme.typography.titleSmall)
        Text(
            "در پایان مرور، دکمه ثبت روزانه برای این عادت نشان داده می‌شود",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.S1))
        ChipPicker(
            options = listOf<Pair<Long?, String>>(null to "بدون عادت") + habits.map { it.id to it.name },
            selected = habitId,
            onSelect = { habitId = it },
        )
        Spacer(Modifier.height(Spacing.S2))
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChipPicker(
    options: List<Pair<Long?, String>>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
        verticalArrangement = Arrangement.spacedBy(Spacing.S2),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { (id, label) ->
            HamChip(
                label = label,
                selected = id == selected,
                onClick = { onSelect(id) },
            )
        }
    }
}
