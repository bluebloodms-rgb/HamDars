package com.hamdars.app.debug

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.google.gson.JsonObject
import com.hamdars.app.ai.agent.AiAction
import com.hamdars.app.ai.agent.AiActionConfirmPresenter
import com.hamdars.app.ai.agent.AiTool
import com.hamdars.app.ai.agent.ToolRegistry
import com.hamdars.app.ui.theme.HamdarsTheme
import com.hamdars.app.ui.screens.ai.AiActionConfirmation

/**
 * DEBUG-BUILDS-ONLY host for the agent confirmation dialog.
 *
 *   adb shell am start -n com.hamdars.app/.debug.AiConfirmPreviewActivity \
 *     --es variant create|delete
 *
 * The dialog is new UI with no host screen yet (the chat surface is blocked on a
 * reference mockup), and a composable that has never been rendered on a device is
 * a guess, not a verification. This gives it a real render under the real theme
 * in the real forced-RTL locale, which is where the RTL walk happens.
 *
 * Release builds never merge this file, so the class is absent from the release
 * APK — asserted in TEST_REPORT.
 */
class AiConfirmPreviewActivity : ComponentActivity() {

    /**
     * Read into state, not read once in onCreate: `am start` against an activity
     * that is already on top delivers [onNewIntent] and never calls onCreate
     * again, so a plain `intent.getStringExtra` in onCreate silently shows the
     * FIRST variant for every subsequent launch. That produced three identical
     * screenshots before it was caught.
     */
    private val variantState = mutableStateOf("create")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        variantState.value = readVariant(intent)
        setContent {
            val variant = variantState.value
            HamdarsTheme {
                AiActionConfirmation(
                    action = sampleAction(variant),
                    provenance = sampleProvenance(variant),
                    onConfirm = { finish() },
                    onDismiss = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        variantState.value = readVariant(intent)
    }

    private fun readVariant(i: Intent?): String = i?.getStringExtra("variant") ?: "create"

    private fun sampleProvenance(variant: String): String? = when (variant) {
        "delete" -> "کار گزارش کار رو حذف کن"
        "update" -> "گزارش کار رو عوض کن"
        else -> "فردا ساعت ۱۴ آزمون مدار دارم و گزارش کار را ننوشتم"
    }

    /**
     * A *representative* action per variant: every required field filled, plus the
     * optional ones that carry a long Persian value, because the thing that
     * overflows in Persian is the value column, not the title.
     */
    private fun sampleAction(variant: String): AiAction {
        val tool = when (variant) {
            "delete" -> AiTool.DELETE_TASK
            "update" -> AiTool.UPDATE_TASK
            else -> AiTool.CREATE_TASK
        }
        val params = JsonObject()
        for (f in ToolRegistry.spec(tool).fields) {
            // Everything as a string: the params of a real proposal arrive as
            // JSON primitives of the declared type, and the presenter converts
            // each field by its declared FieldType anyway.
            val value: String = when (f.name) {
                    "title" -> "گزارش کار آزمایشگاه فیزیولوژی کولوریمتری"
                    "type" -> "LAB_REPORT"
                    "priority" -> "HIGH"
                    "status" -> "IN_PROGRESS"
                    "kind" -> "SPECIAL"
                    "dueAt" -> "2026-10-05T14:00"
                    "estimateMinutes" -> "150"
                    "taskId" -> "5"
                    "habitId" -> "3"
                    "courseId" -> "7"
                    "notes" -> "با استاد چک کن و نمودار را هم بگذار"
                    else -> "نمونه"
                }
            params.addProperty(f.name, value)
        }
        return AiAction(
            tool = tool,
            params = params,
            summary = when (variant) {
                "delete" -> "کار «گزارش کار آزمایشگاه فیزیولوژی کولوریمتری» برای همیشه حذف می‌شود"
                "update" -> "کار «گزارش کار» تغییر می‌کند: اولویت بالا، مهلت ۱۳ مهر ۱۴۰۵، ساعت ۱۴:۰۰"
                else -> "کار «گزارش کار آزمایشگاه فیزیولوژی کولوریمتری» ساخته می‌شود"
            },
            destructive = ToolRegistry.spec(tool).destructive,
            suggestionId = 1L,
        )
    }
}
