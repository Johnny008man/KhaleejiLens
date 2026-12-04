package com.khaleejilens.domain.engine

/**
 * Rolling window for the live transcript. The overlay re-reads the same subtitles every few
 * seconds, so a caption is admitted once and again only after the screen shows something new.
 */
class TranscriptBuffer(
    private val maxLines: Int = 60,
    private val lookBack: Int = 8,
    private val similarityLimit: Double = 0.95,
    private val staticAfterPolls: Int = 8,
) {
    data class Line(val source: String, var translation: String? = null) {
        internal var heldPolls: Int = 0

        /** Provider calls that came back without this line; a line the model keeps skipping is not retried forever. */
        internal var attempts: Int = 0
    }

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
            if (!text.isNullOrBlank()) line.translation = text else line.attempts += 1
        }
    }

    /**
     * Records that the screen still shows [visible] and drops the lines that never leave it: an
     * element that survives [staticAfterPolls] polls without changing is player chrome, not
     * speech, even when the wording alone looked like a sentence. Captions change long before
     * that. Returns the removed lines so the card can redraw.
     */
    fun hold(visible: Iterable<String>): List<Line> {
        val shown = visible.map { cleanLine(it) }.filter { it.isNotEmpty() }
        if (shown.isEmpty()) return emptyList()
        val dropped = ArrayList<Line>()
        for (line in items) {
            val still = shown.any { TextDiff.similarity(it, line.source) >= similarityLimit }
            line.heldPolls = if (still) line.heldPolls + 1 else 0
            if (line.heldPolls >= staticAfterPolls) dropped += line
        }
        if (dropped.isNotEmpty()) {
            val removed = dropped.toSet()
            items.removeAll(removed)
        }
        return dropped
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
