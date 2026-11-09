package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.lazhvard.theme.Corner
import com.hamdars.app.ui.lazhvard.theme.Space

/**
 * Bottom sheet for every multi-field form. Actions stay pinned below the
 * scrolling content: [confirmText] (primary, optional for pick-only sheets)
 * and [dismissText].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LzSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
    confirmEnabled: Boolean = true,
    confirmDestructive: Boolean = false,
    dismissText: String = "انصراف",
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = Corner.Sheet, topEnd = Corner.Sheet),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            Text(
                title,
                modifier = Modifier.padding(horizontal = Space.S4),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(Space.S4),
                verticalArrangement = Arrangement.spacedBy(Space.S3),
                content = content,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Space.S4, vertical = Space.S3),
                horizontalArrangement = Arrangement.spacedBy(Space.S2),
            ) {
                if (confirmText != null) LzButton(confirmText, onConfirm, enabled = confirmEnabled, destructive = confirmDestructive)
                LzTextButton(dismissText, onDismiss)
            }
        }
    }
}
