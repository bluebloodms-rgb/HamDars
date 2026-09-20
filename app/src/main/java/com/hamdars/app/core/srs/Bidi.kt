package com.hamdars.app.core.srs

/**
 * Per-string text direction for vocab cards (Persian RTL, English LTR).
 * Pure decision function — the review screen maps [isRtl] to Compose
 * `TextDirection` per string so mixed decks render each side correctly
 * without flipping the whole layout. No Compose types in core/.
 */
object Bidi {

    /** True when the first strong-directional char is RTL (Hebrew/Arabic blocks). */
    fun isRtl(text: String): Boolean {
        for (c in text) {
            val dir = Character.getDirectionality(c)
            if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
            ) {
                return true
            }
            if (dir == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false
        }
        return false
    }
}
