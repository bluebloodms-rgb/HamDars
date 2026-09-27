package com.hamdars.app.ui.screens.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.ai.data.toUi
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.settings.AiSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * State for the «بیشتر» hub rows.
 *
 * P0-class bug this exists to prevent: the AI row used to be the hard-coded
 * string `"هوش مصنوعی (خاموش)"`, so it reported a mode the app was not in —
 * it read *no* state at all, and no restart could correct it. That is the same
 * failure shape as the WebRemote passphrase that once looked "unset": a label
 * standing in for the truth.
 *
 * The rule here: the row must render the same derived value the rest of the app
 * uses — `AiSettings.toUi()`, which runs the consent gate through
 * `AiSettingsRepository.effectiveMode` (an unconsented REMOTE is *not* reported
 * as remote) — and it must read the repository's Flow so any writer is picked
 * up live. No caching a one-shot read here.
 */
@HiltViewModel
class MoreVm @Inject constructor(
    settings: AiSettingsRepository,
) : ViewModel() {

    /** The effective, consent-gated mode straight from the settings table. */
    val aiMode: StateFlow<AiMode> = settings.observeSettings()
        .map { it.toUi().mode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiMode.NONE)

    companion object {
        /**
         * The row's label. Kept as a pure function of the mode so the wording is
         * testable without a device, and so the row cannot drift from the state.
         */
        fun aiLabel(mode: AiMode): String = when (mode) {
            AiMode.NONE -> "هوش مصنوعی (خاموش)"
            AiMode.LOCAL -> "هوش مصنوعی (روی دستگاه)"
            AiMode.REMOTE -> "هوش مصنوعی (از راه دور)"
        }

        /**
         * The chat row's label. The mode is shown because chat only works
         * remotely, and a row that silently does nothing when the mode is LOCAL
         * reads as a bug — better to say so before the tap.
         */
        fun chatLabel(mode: AiMode): String = when (mode) {
            AiMode.REMOTE -> "گفتگو با همیار (روی سرور)"
            else -> "گفتگو با همیار (فقط با سرور)"
        }
    }
}
