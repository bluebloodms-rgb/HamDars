package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hamdars.app.ui.theme.DebugTheme

/**
 * DEBUG-BUILDS-ONLY receiver to force the app theme for on-device verification
 * of §10 dark mode (which normally follows the OS). Sets a shared preference
 * that HamdarsTheme reads at compose time; reload the app after sending.
 *
 *   adb shell am broadcast -n com.hamdars.app/.debug.ThemeDebugReceiver \
 *     -a com.hamdars.app.SET_THEME --es scheme dark   # or light / system
 *
 * Release builds never include this receiver file.
 */
class ThemeDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.hamdars.app.SET_THEME") return
        val scheme = (intent.getStringExtra("scheme") ?: "system").toLowerCase()
        if (scheme !in setOf("dark", "light", "system")) return
        val prefs = context.getSharedPreferences(DebugTheme.PREFS, Context.MODE_PRIVATE)
        if (scheme == "system") prefs.edit().remove(DebugTheme.KEY_SCHEME).apply()
        else prefs.edit().putString(DebugTheme.KEY_SCHEME, scheme).apply()
        android.util.Log.i("HamdarsTheme", "theme override set to $scheme")
    }
}