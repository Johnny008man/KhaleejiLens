package com.khaleejilens.domain.engine

/**
 * Rolling window for the live transcript. The overlay re-reads the same subtitles every few
 * seconds, so a caption is admitted once and again only after the screen shows something new.
 */
class TranscriptBuffer(
    private val maxLines: Int = 60,
    private val lookBack: Int = 8,
    private val similarityLimit: Double = 0.95,
) {
    data class Line(val source: String, var translation: String? = null)

    private val items = ArrayList<Line>()

    val size: Int get() = items.size

    fun snapshot(): List<Line> = items.toList()

    /** Returns only the lines that were not already on screen, in reading order. */
    fun accept(candidates: Iterable<String>): List<Line> {
        val added = ArrayList<Line>()
        for (raw in candidates) {
            val text = cleanLine(raw)
            if (text.isEmpty()) continue
            if (isRepeat(text)) continue
            val line = Line(text)
            items += line
            added += line
            while (items.size > maxLines) items.removeAt(0)
        }
        return added
    }

    /** Attaches provider output; the map is keyed from 1 in the order [accept] returned. */
    fun complete(added: List<Line>, translations: Map<Int, String>) {
        added.forEachIndexed { index, line ->
            val text = translations[index + 1]?.trim()
            if (!text.isNullOrBlank()) line.translation = text
        }
    }

    fun clear() = items.clear()

    private fun cleanLine(raw: String): String =
        TextDiff.cleanOcrText(raw).replace('\n', ' ').replace(Regex("\\s+"), " ").trim()

    private fun isRepeat(text: String): Boolean {
        val from = maxOf(0, items.size - lookBack)
        for (index in from until items.size) {
            if (TextDiff.similarity(items[index].source, text) >= similarityLimit) return true
        }
        return false
    }
}
