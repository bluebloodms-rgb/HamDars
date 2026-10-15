package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.hamdars.app.ui.theme.Radius

/**
 * Preview entry points for HamSkeleton — not executed as unit tests but
 * available in the Compose Preview tool (Android Studio / IntelliJ).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_Default_Light", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonDefaultPreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSkeletonPreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_Default_Dark", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonDefaultPreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSkeletonPreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_Line_Light", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonLinePreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSkeletonLinePreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_Line_Dark", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonLinePreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSkeletonLinePreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_Card_Light", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonCardPreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSkeletonCardPreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_Card_Dark", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonCardPreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSkeletonCardPreviewContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_CustomShape_Light", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonCustomShapePreviewLight() {
    HamdarsTheme(darkTheme = false) {
        HamSkeletonCustomShapeContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_CustomShape_Dark", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonCustomShapePreviewDark() {
    HamdarsTheme(darkTheme = true) {
        HamSkeletonCustomShapeContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "HamSkeleton_RTL", group = "HamSkeleton", showBackground = true)
@Composable
fun HamSkeletonRtlPreview() {
    // RTL is forced app-wide via HamdarsTheme
    HamdarsTheme(darkTheme = false) {
        HamSkeletonPreviewContent()
    }
}

@Composable
private fun HamSkeletonPreviewContent() {
    Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("HamSkeleton Default (200x100)", fontSize = 14.sp)
        HamSkeleton(
            modifier = Modifier.size(200.dp, 100.dp),
        )

        Text("HamSkeleton Fill Width (height=60)", fontSize = 14.sp)
        HamSkeleton(
            modifier = Modifier.fillMaxWidth().height(60.dp),
        )

        Text("HamSkeleton Square (80x80)", fontSize = 14.sp)
        HamSkeleton(
            modifier = Modifier.size(80.dp, 80.dp),
        )
    }
}

@Composable
private fun HamSkeletonLinePreviewContent() {
    Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("HamSkeletonLine - Default (fill width, 16dp)", fontSize = 14.sp)
        HamSkeletonLine()

        Text("HamSkeletonLine - Fixed width (150dp)", fontSize = 14.sp)
        HamSkeletonLine(width = 150.dp)

        Text("HamSkeletonLine - Custom height (24dp)", fontSize = 14.sp)
        HamSkeletonLine(height = 24.dp)

        Text("HamSkeletonLine - Multiple lines", fontSize = 14.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { HamSkeletonLine() }
        }
    }
}

@Composable
private fun HamSkeletonCardPreviewContent() {
    Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("HamSkeletonCard - Default (80dp height)", fontSize = 14.sp)
        HamSkeletonCard()

        Text("HamSkeletonCard - Custom height (120dp)", fontSize = 14.sp)
        HamSkeletonCard(height = 120.dp)

        Text("HamSkeletonCard - List of cards", fontSize = 14.sp)
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            repeat(3) { HamSkeletonCard() }
        }
    }
}

@Composable
private fun HamSkeletonCustomShapeContent() {
    Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("HamSkeleton - Custom shape (Radius.Card = 18dp)", fontSize = 14.sp)
        HamSkeleton(
            modifier = Modifier.size(200.dp, 100.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.Card),
        )

        Text("HamSkeleton - Custom shape (Radius.Sheet = 28dp)", fontSize = 14.sp)
        HamSkeleton(
            modifier = Modifier.size(200.dp, 100.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.Sheet),
        )

        Text("HamSkeleton - Custom shape (4dp small)", fontSize = 14.sp)
        HamSkeleton(
            modifier = Modifier.size(200.dp, 100.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
        )
    }
}