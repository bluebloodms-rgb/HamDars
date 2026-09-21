package com.hamdars.app.ai.bench

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hamdars.app.ai.parse.TaskDraftParser
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.ai.prompt.PromptTemplates
import com.hamdars.app.ai.provider.local.LocalAiProvider
import com.hamdars.app.ai.provider.local.OnDeviceEngine
import com.hamdars.app.core.time.DefaultAppClock
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Item-1 model comparison: runs the 20 fixed Persian NL_PARSE prompts
 * (test-evidence/fixtures/nlparse_fa_20.json) through each candidate .task
 * file with production prompt-building, and writes per-model results JSON
 * to /data/local/tmp/bench_<name>.json for the TEST_REPORT table.
 *
 * Models under test: instrumentation arg "models" (comma-separated absolute
 * paths); default = every *.task in /data/local/tmp except badmodel.bin.
 * tokens/sec is estimated as chars/2 (same CHARS_PER_TOKEN convention as
 * LocalAiProvider) — MediaPipe exposes no tokenizer counter.
 */
@RunWith(AndroidJUnit4::class)
class ModelBenchTest {

    @Test
    fun benchAllModels() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val target = inst.targetContext
        val fixture = JSONObject(
            inst.context.assets.open("nlparse_fa_20.json")
                .bufferedReader().use { it.readText() },
        )
        val prompts = fixture.getJSONArray("prompts")
        assertEquals("fixture must hold exactly 20 prompts", 20, prompts.length())
        val courses = mutableListOf<String>()
        val courseArr = fixture.getJSONArray("courses")
        for (i in 0 until courseArr.length()) courses.add(courseArr.getString(i))

        val clock = DefaultAppClock(target.applicationContext)
        val today = clock.today()
        val system = PromptTemplates.nlTaskParse(today)

        val arg = androidx.test.platform.app.InstrumentationRegistry.getArguments()
            .getString("models").orEmpty()
        val models = if (arg.isBlank()) {
            val files: List<File> =
                File("/data/local/tmp").listFiles()?.toList().orEmpty()
            files.filter { it.name.endsWith(".task") && it.name != "badmodel.bin" }
                .map { it.absolutePath }
        } else {
            arg.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
        assertTrue("no candidate model files found", models.isNotEmpty())

        for (path in models) {
            benchOne(target, path, system, courses, prompts, today.toString())
        }
    }

    private fun benchOne(
        target: android.content.Context,
        path: String,
        system: String,
        courses: List<String>,
        prompts: JSONArray,
        todayIso: String,
    ) {
        val file = File(path)
        assertTrue("missing model file $path", file.exists())
        val engine = OnDeviceEngine(target.applicationContext)
        val results = JSONArray()
        val loadT0 = SystemClock.elapsedRealtime()
        engine.load(file, 1024)
        val loadMs = SystemClock.elapsedRealtime() - loadT0
        try {
            for (i in 0 until prompts.length()) {
                val sentence = prompts.getString(i)
                val user = PromptTemplates.nlTaskParseUser(sentence, courses)
                val prompt = LocalAiProvider.fitPrompt(system, user, 1024, 256)
                if (prompt == null) {
                    results.put(JSONObject().put("i", i).put("error", "prompt-overflow"))
                    continue
                }
                val t0 = SystemClock.elapsedRealtime()
                var out = ""
                var valid = false
                try {
                    out = engine.generate(prompt)
                    // Lenient production parser decides validity (never throws).
                    valid = TaskDraftParser.parse(out, java.time.LocalDate.parse(todayIso)) is TaskDraftResult.Parsed
                } catch (e: Exception) {
                    out = "ENGINE_ERROR: ${e::class.simpleName}"
                }
                val ms = SystemClock.elapsedRealtime() - t0
                android.util.Log.i(
                    "ModelBench",
                    "ROW model=${file.name} i=$i ms=$ms chars=${out.length} valid=$valid out=«${out.take(300)}»",
                )
                results.put(
                    JSONObject()
                        .put("i", i)
                        .put("ms", ms)
                        .put("chars", out.length)
                        .put("valid", valid),
                )
            }
        } finally {
            engine.unload()
        }
        val summary = JSONObject()
            .put("model", file.name)
            .put("fileBytes", file.length())
            .put("loadMs", loadMs)
            .put("budget", 1024)
            .put("today", todayIso)
            .put("prompts", results)
        // /data/local/tmp is not writable from the test UID — publish via
        // logcat (chunked, always permitted) AND the app filesDir (run-as
        // pullable). Either one suffices for the TEST_REPORT table.
        val payload = summary.toString()
        payload.chunked(3500).forEachIndexed { idx, chunk ->
            android.util.Log.i("ModelBench", "SUMMARY ${file.name} part$idx: $chunk")
        }
        try {
            File(target.filesDir, "bench_${file.nameWithoutExtension}.json").writeText(payload)
        } catch (e: Exception) {
            android.util.Log.w("ModelBench", "filesDir write failed: ${e.message}")
        }
        assertEquals("model ${file.name} must complete all 20 prompts", 20, results.length())
    }
}
