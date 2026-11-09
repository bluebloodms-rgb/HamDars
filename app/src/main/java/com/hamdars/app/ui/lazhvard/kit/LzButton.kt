package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.lazhvard.theme.Corner
import com.hamdars.app.ui.lazhvard.theme.MinTarget
import com.hamdars.app.ui.lazhvard.theme.Space

private val ButtonShape = RoundedCornerShape(Corner.Input)
private val ButtonPadding = PaddingValues(horizontal = Space.S5, vertical = Space.S2)

@Composable
private fun ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Space.S2))
    }
    Text(text)
}

/** The one primary action of a screen. Verb-first label («ذخیره»). */
@Composable
fun LzButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    destructive: Boolean = false,
) = Button(
    onClick = onClick,
    modifier = modifier.heightIn(min = MinTarget),
    enabled = enabled,
    shape = ButtonShape,
    colors = if (destructive) {
        ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        )
    } else ButtonDefaults.buttonColors(),
    contentPadding = ButtonPadding,
) { ButtonLabel(text, icon) }

@Composable
fun LzTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) = FilledTonalButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = MinTarget),
    enabled = enabled,
    shape = ButtonShape,
    contentPadding = ButtonPadding,
) { ButtonLabel(text, icon) }

@Composable
fun LzTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) = TextButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = MinTarget),
    enabled = enabled,
    shape = ButtonShape,
) { ButtonLabel(text, icon) }

/** Icon-only button. [description] is mandatory (Persian contentDescription). */
@Composable
fun LzIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = IconButton(
    onClick = onClick,
    modifier = modifier.size(MinTarget),
    enabled = enabled,
) { Icon(icon, contentDescription = description) }
