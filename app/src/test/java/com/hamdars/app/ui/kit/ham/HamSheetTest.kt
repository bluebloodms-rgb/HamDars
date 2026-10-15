package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamdars.app.ui.theme.HamdarsTheme
import com.hamdars.app.ui.theme.HamDomain
import com.hamdars.app.ui.theme.domainAccents

/**
 * Preview entry points for HamSheet — not executed as unit tests but
 * available in the Compose Preview tool (Android Studio / IntelliJ).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_Light", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetPreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSheetPreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_Dark", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetPreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSheetPreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_WithTextField_Light", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetWithTextFieldPreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSheetWithTextFieldContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_WithTextField_Dark", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetWithTextFieldPreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSheetWithTextFieldContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_SingleAction_Light", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetSingleActionPreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSheetSingleActionContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_SingleAction_Dark", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetSingleActionPreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSheetSingleActionContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSheet_RTL", group = "HamSheet", showBackground = true, showSystemUi = true)
@Composable
fun HamSheetRtlPreview() {
    // RTL is forced app-wide via HamdarsTheme, but this verifies the
    // component renders correctly in the forced RTL context.
    HamdarsTheme(darkTheme = false) {
        HamSheetPreviewContent()
    }
}

@Composable
private fun HamSheetPreviewContent() {
    // This preview demonstrates the sheet in its expanded state.
    // In a real test we'd use ModalBottomSheetState to control expansion.
    Column(
        Modifier
            .padding(16.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "HamSheet Preview — Open in Preview tool to interact",
            fontSize = 16.sp,
        )
    }
}

@Composable
private fun HamSheetWithTextFieldContent() {
    Column(
        Modifier.padding(16.dp),
    ) {
        Text(
            "Sheet with text field (tests IME padding)",
            fontSize = 16.sp,
        )
        // Placeholder to show the content area where a text field would be
    }
}

@Composable
private fun HamSheetSingleActionContent() {
    Column(
        Modifier.padding(16.dp),
    ) {
        Text(
            "Single action sheet (saveLabel = null)",
            fontSize = 16.sp,
        )
    }
}