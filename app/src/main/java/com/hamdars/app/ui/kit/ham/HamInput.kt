package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Radius

/**
 * Persian input field (v3): label + optional helper + inline error (never
 * modal, §14.4). Radius 14. Callers pass Persian strings; numeric callers
 * normalize via `toLatinDigits()` before parsing (existing rule).
 */
@Composable
fun HamInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    helper: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = (error ?: helper)?.let { { Text(it) } },
        isError = error != null,
        singleLine = singleLine,
        shape = RoundedCornerShape(Radius.Input),
        trailingIcon = trailing,
        modifier = modifier.fillMaxWidth(),
    )
}
