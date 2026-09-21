package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.Spacing

/**
 * Debug-only component gallery (D3): every Ham component in every state.
 * Routed only in DEBUG builds (see HamdarsNavApp + More entry guards).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HamGalleryScreen(onBack: () -> Unit = {}) {
    var showSheet by remember { mutableStateOf(false) }
    var chipOn by remember { mutableStateOf(true) }
    var inputText by remember { mutableStateOf("") }
    var navSel by remember { mutableStateOf(0) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.S4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("برگشت") }
            Text("گالری کامپوننت", style = MaterialTheme.typography.headlineSmall)
        }
        GallerySection("دکمه‌ها") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
                HamButton("پر", onClick = {})
                HamButton("پر (غیرفعال)", onClick = {}, enabled = false)
                HamButton("پر (در حال بارگذاری)", onClick = {}, loading = true)
                HamButton("تونال", onClick = {}, variant = HamButtonVariant.Tonal)
                HamButton("متنی", onClick = {}, variant = HamButtonVariant.Text)
                HamButton("+", onClick = {}, variant = HamButtonVariant.Icon, icon = {
                    Icon(Icons.Default.Add, contentDescription = "افزودن")
                })
            }
        }
        GallerySection("چیپ‌ها") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
                HamChip("روشن", selected = chipOn, onClick = { chipOn = !chipOn })
                HamChip("خاموش", selected = false, onClick = {})
                HamChip("غیرفعال", selected = false, onClick = {}, enabled = false)
            }
        }
        GallerySection("ورودی‌ها") {
            HamInput(value = inputText, onValueChange = { inputText = it }, label = "نام", helper = "راهنما")
            Spacer(Modifier.height(Spacing.S2))
            HamInput(value = "", onValueChange = {}, label = "نام", error = "نام نمی‌تونه خالی باشه")
        }
        GallerySection("برگه (HamSheet)") {
            HamButton("باز کردن برگه نمایشی", onClick = { showSheet = true }, variant = HamButtonVariant.Tonal)
        }
        GallerySection("ردیف‌ها") {
            HamCard {
                HamListRow("درس‌ها و کلاس‌ها", onClick = {}, showDivider = true)
                HamListRow("گزارش هفتگی", subtitle = "شنبه تا جمعه", onClick = {}, showDivider = false)
            }
        }
        GallerySection("حلقه‌های پیشرفت") {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S4)) {
                HamProgressRing(0f, 72.dp, label = "۰٪")
                HamProgressRing(0.25f, 72.dp, label = "۲۵٪")
                HamProgressRing(0.75f, 72.dp, label = "۷۵٪")
                HamProgressRing(1f, 72.dp, label = "۱۰۰٪")
            }
        }
        GallerySection("اسکلت‌های بارگذاری") {
            HamSkeleton(width = 200.dp, height = 20.dp)
            Spacer(Modifier.height(Spacing.S2))
            HamSkeleton(width = 140.dp, height = 20.dp)
        }
        GallerySection("حالت‌های خالی") {
            HamEmptyState(HamEmptyArt.Tasks, "هنوز تسکی نداری", "با دکمه تسک جدید اولین تسکت رو اضافه کن")
            HamEmptyState(HamEmptyArt.Courses, "هنوز درسی نداری", "از بخش بیشتر اضافه کن")
            HamEmptyState(HamEmptyArt.Vocab, "دسته‌ای نیست", "اولین دسته را بساز")
            HamEmptyState(HamEmptyArt.Report, "سابقه‌ای نیست", "بعد از یک هفته مطالعه برمی‌گرد", actionLabel = "باشه", onAction = {})
        }
        GallerySection("نوار ناوبری") {
            HamNavBar(
                items = listOf(
                    HamNavItem("امروز", Icons.Default.Home, "امروز"),
                    HamNavItem("تسک‌ها", Icons.Default.Check, "تسک‌ها"),
                    HamNavItem("بیشتر", Icons.Default.Settings, "بیشتر"),
                ),
                selected = navSel,
                onSelect = { navSel = it },
            )
        }
        Spacer(Modifier.height(Spacing.S7))
    }
    if (showSheet) {
        HamSheet(title = "برگه نمایشی", onDismiss = { showSheet = false }, onSave = { showSheet = false }) {
            HamInput(value = "", onValueChange = {}, label = "فیلد نمایشی")
        }
    }
}

@Composable
private fun GallerySection(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(Spacing.S4))
    Text(title, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(Spacing.S2))
    content()
}
