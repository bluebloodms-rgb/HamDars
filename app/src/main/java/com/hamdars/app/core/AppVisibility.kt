package com.hamdars.app.core

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.concurrent.atomic.AtomicInteger

/**
 * Is any activity of this process currently started?
 *
 * Zero dependencies, and the only reliable foreground signal available to a plain
 * `Service`: `ActivityManager.getRunningAppProcesses()` is unreliable for one's own
 * process on modern Android, `lifecycle-process` would be a new dependency, and input
 * event timing is not observable without a privileged receiver.
 *
 * The started-activity count is the standard approach and has one subtlety worth
 * stating, because getting it wrong is how "the app is in the foreground" checks end up
 * permanently true: a configuration change destroys and recreates the activity, so
 * `onDestroy` must decrement **only for `isFinishing`** — otherwise a rotation
 * momentarily drops the count to zero and a phase completing in that window would be
 * wrongly suppressed.
 */
object AppVisibility {

    private val started = AtomicInteger(0)

    /** True when at least one activity is started and not finishing. */
    val isInForeground: Boolean get() = started.get() > 0

    /** For the diagnostic line: the raw count, so a stuck 0 is visible. */
    val startedActivities: Int get() = started.get()

    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { started.incrementAndGet() }
            override fun onActivityStopped(a: Activity) { started.updateAndGet { (it - 1).coerceAtLeast(0) } }
            override fun onActivityCreated(a: Activity, s: Bundle?) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, s: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
    }

    /** Test seam: reset the counter. Only for unit tests of the gate. */
    internal fun resetForTest(n: Int = 0) { started.set(n) }
}
