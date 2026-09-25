package com.hamdars.app.ui.screens.vocab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
    private val _queues = kotlinx.coroutines.flow.MutableStateFlow<List<VocabService.DeckQueue>>(emptyList())
    val queues: kotlinx.coroutines.flow.StateFlow<List<VocabService.DeckQueue>> = _queues

    private val _hasDecks = kotlinx.coroutines.flow.MutableStateFlow(false)
    val hasDecks: kotlinx.coroutines.flow.StateFlow<Boolean> = _hasDecks

    fun refresh() = viewModelScope.launch {
        _queues.value = vocab.decksWithQueue()
        _hasDecks.value = vocab.allDecks().isNotEmpty()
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
    val queues by viewModel.queues.collectAsState()
    val hasDecks by viewModel.hasDecks.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VocabService.DeckQueue?>(null) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                text = { Text("دسته جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.S4),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack) { Text("برگشت") }
                Text("واژگان", style = MaterialTheme.typography.headlineSmall)
            }
            Spacer(Modifier.height(Spacing.S2))
            if (queues.isEmpty()) {
                if (hasDecks) {
                    // Decks exist but nothing is due: all caught up.
                    HamEmptyState(
                        art = HamEmptyArt.Vocab,
                        message = "همه مرورها تمام شد",
                        actionHint = "کارت‌های بعدی سر موعد می‌رسند",
                    )
                } else {
                    HamEmptyState(
                        art = HamEmptyArt.Vocab,
                        message = "دسته‌ای نیست",
                        actionHint = "اولین دسته را بساز، بعد لغت‌ها را اضافه کن",
                        actionLabel = "دسته جدید",
                        onAction = { showCreate = true },
                    )
                }
            } else {
                queues.forEach { q ->
                    com.hamdars.app.ui.kit.ham.HamCard(onClick = { onOpenDeck(q.deck.id) }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(Spacing.S4),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(q.deck.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "${PersianDigits.num(q.dueCount + q.newCount)} کارت برای مرور",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HamButton(label = "شروع", onClick = { onStartReview(q.deck.id) })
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
