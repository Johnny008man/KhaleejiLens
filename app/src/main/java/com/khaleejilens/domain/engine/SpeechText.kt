package com.khaleejilens.domain.engine

/**
 * Turns a chat reply into something a voice can read: markdown markers, code blocks, links and
 * table pipes are dropped (a voice reads "asterisk asterisk" out loud otherwise), and a very long
 * answer is cut at the last sentence boundary so the phone does not read a wall of text.
 */
object SpeechText {

    /** True when the text has at least one Arabic letter, so the reply is read with an Arabic voice. */
    fun hasArabic(text: String): Boolean = text.any { it in '\u0600'..'\u06FF' }

    fun spoken(text: String, maxChars: Int = 600): String {
        var value = text
        value = CODE_BLOCK.replace(value, " ")
        value = IMAGE.replace(value, " ")
        value = LINK.replace(value) { it.groupValues[1] }
        value = BULLET.replace(value, " ")
        value = MARKERS.replace(value, " ")
        value = INLINE_CODE.replace(value, " ")
        value = PUNCTUATION_SPACE.replace(value, "$1")
        value = SPACES.replace(value, " ").trim()
        if (value.length <= maxChars) return value
        val cut = value.take(maxChars)
        val boundary = cut.indexOfLast { it == '.' || it == '!' || it == '?' || it == '؟' || it == '۔' }
        val kept = if (boundary > maxChars / 3) cut.take(boundary + 1) else cut
        return kept.trim()
    }

    private val CODE_BLOCK = Regex("```[\\s\\S]*?```")
    private val IMAGE = Regex("!\\[[^\\]]*]\\([^)]*\\)")
    private val LINK = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val BULLET = Regex("(?m)^\\s*(?:[-*+•]|\\d+[.)])\\s+")
    private val MARKERS = Regex("[*_#>`~|]+")
    private val INLINE_CODE = Regex("`")
    private val PUNCTUATION_SPACE = Regex("\\s+([،؛؟!.,:])")
    private val SPACES = Regex("\\s+")
}
