package com.khaleejilens.domain.engine

import kotlin.math.max

/**
 * Screen-diff helpers: auto-translate only re-translates when the visible text actually changes.
 */
object TextDiff {

    fun normalizeForCompare(text: String): String =
        text.lowercase()
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    fun similarity(a: String, b: String): Double {
        val x = normalizeForCompare(a)
        val y = normalizeForCompare(b)
        if (x.isEmpty() && y.isEmpty()) return 1.0
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val distance = levenshtein(x, y)
        return 1.0 - distance.toDouble() / max(x.length, y.length)
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                current[j] = minOf(
                    current[j - 1] + 1,
                    previous[j] + 1,
                    previous[j - 1] + cost,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    /** Drops OCR noise: single characters, repeated punctuation, and duplicate lines. */
    fun cleanOcrText(raw: String): String =
        raw.lineSequence()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.count { c -> c.isLetterOrDigit() } >= 2 }
            .filter { line -> line.any { it.isLetter() || ScriptDetector.isArabicChar(it) } }
            .distinct()
            .joinToString("\n")
}
