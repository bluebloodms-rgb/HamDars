package com.hamdars.app.core.time

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Time abstraction required by the project spec (§12.4):
 * NO class may call system time directly — everything goes through this.
 * Debug builds can override "now" via the FakeClockReceiver (see src/debug).
 */
interface AppClock {
    fun now(): LocalDateTime
    fun today(): LocalDate = now().toLocalDate()
}

/** Reads the debug fake-now preference; falls back to the real system time. */
@Singleton
class DefaultAppClock @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppClock {

    override fun now(): LocalDateTime {
        // Fake-now, if set by the debug receiver, is stored as an ISO string.
        val fake = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FAKE_NOW, null)
        return fake?.let {
            try {
                LocalDateTime.parse(it)
            } catch (e: Exception) {
                null // never crash on a malformed override
            }
        } ?: LocalDateTime.now()
    }

    companion object {
        const val PREFS = "hamdars_debug_clock"
        const val KEY_FAKE_NOW = "fake_now"
    }
}
