package com.hamdars.app.ui.screens.more

/**
 * Battery-optimization status mapping (item 5). Pure Kotlin on purpose: the
 * mapping is the part worth testing, and it must not need a live
 * `PowerManager` to be exercised.
 *
 * Samsung (One UI) is called out separately because it is the OEM that
 * actually kills exact alarms for non-exempted apps, and its exemption screen
 * is not the AOSP one — a user who follows the generic path and sees nothing
 * change needs to be told where Samsung keeps it.
 */
object BatteryOptimization {

    /** What the settings row should say, given `isIgnoringBatteryOptimizations`. */
    data class Status(
        /** True when the app is exempt (AOSP: "ignoring battery optimizations"). */
        val exempt: Boolean,
        /** Row headline. */
        val title: String,
        /** Label of the deep-link button. */
        val actionLabel: String,
        /** True when the guidance block must be visible. */
        val showGuidance: Boolean,
    )

    /**
     * @param exempt value of `PowerManager.isIgnoringBatteryOptimizations(pkg)`.
     *   `null` = the query itself failed, which is treated as NOT exempt
     *   (fail-safe: we still nag, and the deep link is still offered).
     * @param isSamsung whether the device maker is Samsung — selects the
     *   Samsung-specific wording.
     */
    fun status(exempt: Boolean?, isSamsung: Boolean): Status {
        val isExempt = exempt == true
        val title = if (isExempt) {
            "بهینه‌سازی باتری: خاموش — یادآوری‌ها به‌موقع می‌رسند"
        } else {
            "بهینه‌سازی باتری: روشن — یادآوری‌ها ممکن است دیر برسند"
        }
        val actionLabel = if (isExempt) "مدیریت" else "خاموش کردن"
        // Guidance is for the actionable case only: once exempt, telling the
        // user to un-exempt is noise.
        val showGuidance = !isExempt
        return Status(isExempt, title, actionLabel, showGuidance)
    }

    /** Persian guidance text; Samsung gets its real navigation path. */
    fun guidance(isSamsung: Boolean): String = if (isSamsung) {
        "در گوشی‌های سامسونگ، برنامه‌هایی که از بهینه‌سازی باتری خارج نشده‌اند، " +
            "یادآوری‌ها را دیر یا اصلاً اجرا نمی‌کنند. مسیر سامسونگ: " +
            "تنظیمات ← باتری ← مصرف باتری برنامه ← هم‌درس ← بدون محدودیت."
    } else {
        "برای رسیدن به‌موقع یادآوری‌ها، هم‌درس را از بهینه‌سازی باتری خارج کن."
    }

    /** True when the device maker is Samsung (used to pick the guidance). */
    fun isSamsung(manufacturer: String?): Boolean =
        manufacturer.equals("samsung", ignoreCase = true)

    /**
     * Which system screen to open.
     *
     * `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (with `package:` URI) is the direct
     * AOSP dialog and is what we use everywhere else. On Samsung/One UI it
     * resolves but does NOTHING — verified on SM-A546E: the intent "succeeds",
     * no exception is thrown, and focus never leaves the app, so the user taps
     * the button and appears to get no response. There we open the battery
     * *list* page instead, which is the exact path the guidance names and which
     * was verified to work.
     */
    enum class DeepLinkTarget {
        /** Per-app exemption dialog (AOSP). */
        APP_REQUEST,

        /** The "all apps" battery list (Samsung path). */
        APP_LIST,
    }

    fun deepLinkTarget(isSamsung: Boolean): DeepLinkTarget =
        if (isSamsung) DeepLinkTarget.APP_LIST else DeepLinkTarget.APP_REQUEST

    /** Fallback chain: if the chosen screen cannot be resolved, try the other. */
    fun deepLinkTargets(isSamsung: Boolean): List<DeepLinkTarget> =
        listOf(deepLinkTarget(isSamsung), DeepLinkTarget.APP_LIST, DeepLinkTarget.APP_REQUEST)
            .distinct()
}
