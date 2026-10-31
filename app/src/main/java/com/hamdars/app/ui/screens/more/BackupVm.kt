package com.hamdars.app.ui.screens.more

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.service.BackupService
import com.hamdars.app.service.BackupSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import com.hamdars.app.core.time.AppClock
import javax.inject.Inject
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class BackupVm @Inject constructor(
    private val backup: BackupService,
    private val clock: AppClock,
    @ApplicationContext private val appCtx: Context,
) : ViewModel() {

    /** Reactive UI state. Held in a MutableStateFlow so mutations from
     *  coroutines (which hop threads) reliably re-render the screen. */
    data class UiState(
        val busy: Boolean = false,
        val message: String? = null,
        val preview: Pair<BackupSummary, String>? = null,
    )

    private val flow = kotlinx.coroutines.flow.MutableStateFlow(UiState())

    val state: kotlinx.coroutines.flow.StateFlow<UiState> = flow.asStateFlow()

    private fun setBusy(b: Boolean) { flow.value = flow.value.copy(busy = b) }
    private fun setMessage(m: String?) { flow.value = flow.value.copy(message = m) }
    private fun setPreview(p: Pair<BackupSummary, String>?) { flow.value = flow.value.copy(preview = p) }

    private fun fileName(prefix: String) = "$prefix-${clock.today()}.json"

    /** Save full-DB JSON to Downloads/HamDars (§6: save to file). */
    fun exportToDownloads() = viewModelScope.launch {
        setBusy(true); setMessage(null)
        runCatching {
            val json = backup.exportJson()
            val name = fileName("hamdars-backup")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HamDars")
                }
                val resolver = appCtx.contentResolver
                val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("insert failed")
                resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    ?: throw IllegalStateException("write failed")
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "HamDars")
                dir.mkdirs()
                File(dir, name).writeText(json)
            }
            setMessage("ذخیره شد در دانلودها: HamDars/$name")
        }.onFailure { setMessage("خطا در خروجی: ${it.message}") }
        setBusy(false)
    }

    /** Open the system share sheet with the backup file (§6: share). */
    fun shareBackup(context: Context) = viewModelScope.launch {
        setBusy(true); setMessage(null)
        runCatching {
            val json = backup.exportJson()
            val f = File(appCtx.cacheDir, fileName("hamdars-backup"))
            f.writeText(json)
            val uri = FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "اشتراک پشتیبان هم‌درس"))
        }.onFailure { setMessage("خطا در اشتراک: ${it.message}") }
        setBusy(false)
    }

    /** Validate + summarize a picked file before import (§6: summary + confirm). */
    fun previewImport(json: String) {
        setMessage(null)
        setPreview(try {
            backup.preview(json) to json
        } catch (e: Exception) {
            setMessage(e.message ?: "فایل معتبر نیست")
            null
        })
    }

    fun cancelPreview() = setPreview(null)

    /** Replace all data transactionally (§6). The safety copy is written inside the service (Part C). */
    fun confirmImport() = viewModelScope.launch {
        val (_, json) = flow.value.preview ?: return@launch
        setBusy(true); setMessage(null)
        runCatching {
            backup.importJson(json)
            setPreview(null)
            setMessage("بازیابی انجام شد. نسخه امن قبلی به‌صورت خودکار ذخیره شده است.")
        }.onFailure { setMessage("بازیابی ناموفق بود، داده‌ای تغییر نکرد: ${it.message}") }
        setBusy(false)
    }
}

fun BackupSummary.describeFa(): String {
    fun n(x: Int) = PersianDigits.num(x)
    var s = "${n(courses)} درس، ${n(sessions)} کلاس، ${n(tasks)} تسک، " +
        "${n(fixedBlocks)} بلوک ثابت، ${n(habits)} عادت، ${n(planChunks)} قطعه برنامه، ${n(studyLogs)} گزارش مطالعه"
    if (vocabDecks > 0 || vocabCards > 0) {
        s += "، ${n(vocabDecks)} دسته لغت، ${n(vocabCards)} کارت"
    }
    if (workProjects > 0) {
        s += "، ${n(workProjects)} پروژه، ${n(milestones)} میلستون، ${n(meetingNotes)} یادداشت جلسه"
    }
    if (notes > 0) {
        s += "، ${n(notes)} یادداشت خصوصی"
    }
    return s
}
