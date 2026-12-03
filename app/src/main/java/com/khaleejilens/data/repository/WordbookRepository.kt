package com.khaleejilens.data.repository

import com.khaleejilens.data.db.WordDao
import com.khaleejilens.data.db.WordEntry
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

@Singleton
class WordbookRepository @Inject constructor(
    private val dao: WordDao,
) {
    val words: Flow<List<WordEntry>> = dao.observeAll()
    val count: Flow<Int> = dao.observeCount()
    val dueCount: Flow<Int> = dao.observeDueCount(System.currentTimeMillis())

    fun due(now: Long = System.currentTimeMillis()): Flow<List<WordEntry>> = dao.observeDue(now)

    suspend fun save(
        english: String,
        arabic: String,
        arabizi: String,
        dialectId: String,
        note: String = "",
        example: String = "",
    ): Long {
        if (arabic.isBlank()) return -1L
        val existing = dao.byArabic(arabic.trim())
        if (existing != null) return existing.id
        return dao.insert(
            WordEntry(
                english = english.trim(),
                arabic = arabic.trim(),
                arabizi = arabizi.trim(),
                dialectId = dialectId,
                note = note.trim(),
                example = example.trim(),
            ),
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun random(limit: Int): List<WordEntry> = dao.random(limit)

    /**
     * SM-2 lite: correct answers step through 1/3/7/14/30/60 days, a miss resets the card
     * to the front of the queue and lowers ease.
     */
    suspend fun grade(entry: WordEntry, remembered: Boolean): WordEntry {
        val updated = if (remembered) {
            val nextInterval = when (entry.reps) {
                0 -> 1
                1 -> 3
                2 -> 7
                3 -> 14
                4 -> 30
                else -> min(180, entry.intervalDays * 2)
            }
            entry.copy(
                reps = entry.reps + 1,
                intervalDays = nextInterval,
                ease = min(2.9, entry.ease + 0.05),
                dueAt = System.currentTimeMillis() + nextInterval * DAY_MS,
                learnedAt = if (entry.learnedAt == 0L) System.currentTimeMillis() else entry.learnedAt,
            )
        } else {
            entry.copy(
                reps = 0,
                intervalDays = 0,
                ease = max(1.3, entry.ease - 0.25),
                lapses = entry.lapses + 1,
                dueAt = System.currentTimeMillis() + TEN_MINUTES_MS,
            )
        }
        dao.update(updated)
        return updated
    }

    private companion object {
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val TEN_MINUTES_MS = 10L * 60L * 1000L
    }
}
