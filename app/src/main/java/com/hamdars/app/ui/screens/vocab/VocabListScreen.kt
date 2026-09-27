package com.hamdars.app.ui.screens.vocab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.service.VocabService
import com.hamdars.app.ui.kit.ham.HamButton
import com.hamdars.app.ui.kit.ham.HamEmptyArt
import com.hamdars.app.ui.kit.ham.HamEmptyState
import com.hamdars.app.ui.kit.ham.HamInput
import com.hamdars.app.ui.kit.ham.HamSheet
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class VocabListViewModel @Inject constructor(
    private val vocab: VocabService,
) : ViewModel() {
    private val _decks = kotlinx.coroutines.flow.MutableStateFlow<List<VocabService.DeckSummary>>(emptyList())
    val decks: kotlinx.coroutines.flow.StateFlow<List<VocabService.DeckSummary>> = _decks

    fun refresh() = viewModelScope.launch {
        _decks.value = vocab.deckSummaries()
    }

    fun createDeck(name: String, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { vocab.createDeck(name) }
        refresh()
        onDone()
    }

    fun deleteDeck(id: Long) = viewModelScope.launch {
        runCatching { vocab.deleteDeck(id) }
        refresh()
    }
}

/**
 * Vocabulary deck list (D4, Blossom-native): decks with due/new counts,
 * empty art + CTA, minimal create (name only) + delete with confirm.
 *
 * G1: tapping the card body now opens the deck page (counters, search, card
 * management, single + bulk add). The «شروع» button is kept as the explicit
 * one-tap shortcut straight into the review session, so the owner's daily path
 * stays one tap. Styling is unchanged from D4.
 */
@Composable
fun VocabListScreen(
    onOpenDeck: (Long) -> Unit,
    onStartReview: (Long) -> Unit,
    onBack: () -> Unit = {},
    viewModel: VocabListViewModel = hiltViewModel(),
) {
    val decks by viewModel.decks.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VocabService.DeckSummary?>(null) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                text = { Text("دسته جدید") },
                icon = { Icon(Icons.Default.Add, null) },
                shape = RoundedCornerShape(com.hamdars.app.ui.theme.HamShapes.Fab),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
       // 4dp rule 12dp in from the RTL start (physical right), fixed to the
       // viewport. CenterStart, not CenterEnd: in forced RTL, End is the LEFT.
       Box(Modifier.fillMaxSize()) {
        com.hamdars.app.ui.screens.today.MarginRuleHost(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp),
        )
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 26.dp, end = 24.dp, top = 24.dp),
        ) {
            // The back control stays: this is a pushed route, not a tab, and the
            // mockup has no back affordance to copy. The brand and date move
            // into the mockup's `.top`.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack) {
                    Text("برگشت", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(Spacing.S2))
                Column(Modifier.weight(1f)) {
                    Text(
                        "واژه‌ها",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            com.hamdars.app.ui.screens.today.SectionHead(
                title = "دسته‌ها",
                actionLabel = null,
                onAction = null,
            )
            if (decks.isEmpty()) {
                HamEmptyState(
                    art = HamEmptyArt.Vocab,
                    message = "دسته‌ای نیست",
                    actionHint = "اولین دسته را بساز، بعد لغت‌ها را اضافه کن",
                    actionLabel = "ساخت اولین دسته",
                    onAction = { showCreate = true },
                )
            } else {
                decks.forEach { q ->
                    // Mockup §.list .row: tile, name, counters, chip.
                    com.hamdars.app.ui.screens.today.PaperRow(
                        onClick = { onOpenDeck(q.deck.id) },
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        com.hamdars.app.ui.screens.today.IconTile(
                            icon = Icons.Default.MenuBook,
                            contentDescription = null,
                        )
                        Column(Modifier.weight(1f)) {
                                Text(q.deck.name, style = MaterialTheme.typography.titleLarge)
                                val counters = deckCountersLine(q)
                                Text(
                                    counters,
                                    // mixed digits + Persian: pin the direction so
                                    // the row never flips with the deck name
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDirection = directionOf(counters),
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    nextDueHint(q),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HamButton(
                                label = "شروع",
                                onClick = { onStartReview(q.deck.id) },
                                enabled = q.readyCount > 0,
                            )
                            IconButton(onClick = { deleteTarget = q }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف دسته",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(Spacing.S2))
                }
            }
            Spacer(Modifier.height(Spacing.S7))
        }
    }

    if (showCreate) {
        CreateDeckSheet(
            onDismiss = { showCreate = false },
            viewModel = viewModel,
        )
    }

    deleteTarget?.let { q ->
        ConfirmDialog(
            title = "حذف دسته",
            message = "«${q.deck.name}» و همه کارت‌هایش حذف بشه؟",
            onConfirm = { viewModel.deleteDeck(q.deck.id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

/** «در انتظار ۳ • جدید ۱۲ • مرورشده ۸» — zeros are dropped to keep it short. */
private fun deckCountersLine(q: VocabService.DeckSummary): String = buildList {
    if (q.dueCount > 0) add("در انتظار ${PersianDigits.num(q.dueCount)}")
    if (q.newCount > 0) add("جدید ${PersianDigits.num(q.newCount)}")
    if (q.reviewedToday > 0) add("مرورشده ${PersianDigits.num(q.reviewedToday)}")
}.joinToString(" • ").ifEmpty { "${PersianDigits.num(q.totalCards)} کارت" }

/** Why «شروع» is disabled, so an idle deck explains itself instead of going mute. */
private fun nextDueHint(q: VocabService.DeckSummary): String = when {
    q.totalCards == 0 -> "خالی — برای افزودن کارت ضربه بزن"
    q.readyCount == 0 -> "همه مرورها تمام شد"
    else -> "${PersianDigits.num(q.readyCount)} کارت آماده مرور"
}

@Composable
private fun CreateDeckSheet(
    onDismiss: () -> Unit,
    viewModel: VocabListViewModel,
) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    HamSheet(
        title = "دسته جدید",
        onDismiss = onDismiss,
        onSave = {
            if (name.isBlank()) {
                error = "نام دسته نمی‌تونه خالی باشه"
            } else {
                viewModel.createDeck(name) { onDismiss() }
            }
        },
    ) {
        HamInput(
            value = name,
            onValueChange = { name = it; error = null },
            label = "نام دسته",
            error = error,
        )
    }
}
