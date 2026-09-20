package com.hamdars.app.core.srs

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device queue perf guard (V1): 10,000 seeded cards must build in <50ms
 * on the A54. Runs on device via `connectedDebugAndroidTest` — run
 * `tooling/pretest_backup.sh backup` first (it uninstalls the app).
 */
@RunWith(AndroidJUnit4::class)
class VocabQueuePerfTest {

    @Test
    fun queueBuild_10k_under50ms() {
        val t = 20_000L
        val cards = (1L..10_000L).map { i ->
            SrsQueue.QueueCard(
                id = i,
                dueEpochDay = if (i % 3 == 0L) t - (i % 30) else null,
                createdAt = i,
            )
        }
        val spec = SrsQueue.QueueSpec(10, 200, 0, 0)
        // Warm up JIT, then measure.
        SrsQueue.build(cards, spec, t)
        val start = System.nanoTime()
        val q = SrsQueue.build(cards, spec, t)
        val ms = (System.nanoTime() - start) / 1_000_000.0
        android.util.Log.i("VocabPerf", "10k queue build: $ms ms, size=${q.size}")
        assertTrue("queue build took ${ms}ms", ms < 50.0)
    }
}
