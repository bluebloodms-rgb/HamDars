package com.hamdars.app.ui.screens.ai

import com.hamdars.app.ai.model.ModelInfo

/**
 * Presentation rules for the model list, kept pure so they can be unit-tested
 * without a screen. Both exist because the mockup `19-ai-settings.html` shows a
 * recommended badge and a search field, and both are places where an inline
 * `if` would quietly grow its own untested copy of the policy.
 */
internal object ModelHints {

    /**
     * The «پیشنهاد هم‌درس» badge: null for an ordinary model, or a short Persian
     * reason to badge it.
     *
     * The mockup badges **Gemini 2.5 Flash** with «سریع · پیشنهاد هم‌درس». There is
     * no server-side "recommended" flag in a plain OpenAI `/v1/models` body, so
     * the badge is derived from the id: a small, fast family. That is a
     * *heuristic about latency*, stated as such, not a claim that the model
     * understands Persian coursework better.
     *
     * The check is on the id only, never on the display name, because the display
     * name is whatever the gateway chose and two gateways spell the same model
     * differently.
     *
     * ## Why this matches on TOKEN boundaries and not substrings
     *
     * The first version used `contains` on a separator-stripped id, and badged
     * **`gemini-2.5-pro`** — because `mini` occurs inside `g-mini`. So the Pro
     * model, the expensive one, was labelled the cheap-and-recommended one, which
     * is the single worst row to get wrong on this screen. A gateway that writes
     * `gemini2.5flash` with no separator will now go unbadged; that is the right
     * way round, because a missing badge costs nothing and a wrong one sends the
     * user to the expensive model.
     */
    fun recommendationFa(id: String): String? {
        if (id.isBlank()) return null
        // Split on anything that is not a letter or digit, then compare whole
        // tokens, so `flash` in `gemini-2.5-flash` matches and `mini` in
        // `gemini-2.5-pro` does not.
        // `split`, not `findAll`: a negated character class in `findAll` yields the
        // SEPARATORS, which is the opposite of what is wanted here.
        val tokens = id.lowercase().split(ID_TOKEN).filter { it.isNotEmpty() }
        return if (tokens.any { it in FAST }) BADGE else null
    }

    /**
     * A model is "the recommended one" when it carries a badge.
     */
    fun isRecommended(id: String): Boolean = recommendationFa(id) != null

    private val ID_TOKEN = Regex("[^\\p{L}\\p{N}]+")

    /**
     * Family names only, compared as whole tokens. A size hint cannot be used:
     * `llama-3.1-8b` and `llama-3.1-18b` differ by a digit run, and any rule that
     * reads the size would badge a 70b model as cheap.
     */
    /**
     * The badge text, matching mockup `19-ai-settings.html` verbatim, which reads
     * «سریع · پیشنهاد هم‌درس» — "a classmate's suggestion". Shipped as
     * «پیشنهاد همیار» until the design-package audit (GAP-1) flagged the
     * divergence: a badge that says something the reference does not is a
     * difference a reviewer has to re-derive on every screen, and the reference
     * is the spec.
     *
     * The mockup's «سریع » prefix is deliberately NOT copied. That half is
     * per-model flavour text in the mockup, whereas this subtitle is built from
     * what the gateway actually returned (`description`, `ownedBy`) plus this
     * badge — hardcoding «سریع» would assert a speed claim the app has no way of
     * knowing for an arbitrary id.
     */
    const val BADGE = "پیشنهاد هم‌درس"

    private val FAST = setOf(
        "flash", "mini", "haiku", "small", "turbo", "instant",
    )

    /**
     * Lowercases and drops separators, so `qwen2.5-coder:32b` and
     * `QWEN2_5_CODER_32B` reduce to the same token stream. Persian and Arabic
     * letters are left intact: a Persian query must match a Persian id.
     */
    internal fun normalise(s: String): String = buildString {
        for (c in s.trim().lowercase()) if (c.isLetterOrDigit()) append(c)
    }
}

/**
 * Search over the fetched model list.
 *
 * Matching is **substring, case- and separator-insensitive** on both display name
 * and id, because the user is looking for «فلش» or `flash` or `2.5` and the list
 * may spell any of them differently. Order is preserved so a search reads as a
 * *filter* of the sorted list, not a re-ranking.
 *
 * A blank query returns the input unchanged, which is what makes the empty state
 * reachable only through a real query that matched nothing.
 */
internal object ModelSearch {

    fun filter(models: List<ModelInfo>, query: String): List<ModelInfo> {
        val q = ModelHints.normalise(query)
        if (q.isEmpty()) return models
        return models.filter { m ->
            ModelHints.normalise(m.display).contains(q) ||
                ModelHints.normalise(m.id).contains(q)
        }
    }

    /** The Persian empty state, so the string is worded in exactly one place. */
    fun noMatchFa(query: String): String =
        if (query.isBlank()) "سرویس هیچ مدلی برنگرداند." else "مدلی با این نام پیدا نشد."
}
