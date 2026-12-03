package com.khaleejilens.ui.wordbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaleejilens.data.db.WordEntry
import com.khaleejilens.data.repository.WordbookRepository
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.model.Dialect
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewSession(
    val active: Boolean = false,
    val queue: List<WordEntry> = emptyList(),
    val index: Int = 0,
    val revealed: Boolean = false,
    val remembered: Int = 0,
    val missed: Int = 0,
) {
    val current: WordEntry? get() = queue.getOrNull(index)
    val finished: Boolean get() = active && index >= queue.size
    val progress: Float get() = if (queue.isEmpty()) 0f else index.toFloat() / queue.size
}

data class WordbookUiState(
    val session: ReviewSession = ReviewSession(),
    val filter: String = "",
)

@HiltViewModel
class WordbookViewModel @Inject constructor(
    private val wordbook: WordbookRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val words: StateFlow<List<WordEntry>> = wordbook.words.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val dueCount: StateFlow<Int> = wordbook.dueCount.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        0,
    )

    val settingsFlow = settings.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        com.khaleejilens.data.settings.AppSettings(),
    )

    private val _ui = MutableStateFlow(WordbookUiState())
    val ui: StateFlow<WordbookUiState> = _ui.asStateFlow()

    fun startReview(onlyDue: Boolean = true) = viewModelScope.launch {
        val all = words.value
        val due = all.filter { it.dueAt <= System.currentTimeMillis() }
        val queue = (if (onlyDue && due.isNotEmpty()) due else all).shuffled()
        _ui.update { it.copy(session = ReviewSession(active = true, queue = queue)) }
    }

    fun reveal() = _ui.update {
        it.copy(session = it.session.copy(revealed = true))
    }

    fun grade(remembered: Boolean) = viewModelScope.launch {
        val session = _ui.value.session
        val current = session.current ?: return@launch
        wordbook.grade(current, remembered)
        _ui.update {
            val s = it.session
            it.copy(
                session = s.copy(
                    index = s.index + 1,
                    revealed = false,
                    remembered = s.remembered + if (remembered) 1 else 0,
                    missed = s.missed + if (remembered) 0 else 1,
                ),
            )
        }
    }

    fun endReview() = _ui.update { it.copy(session = ReviewSession()) }

    fun delete(entry: WordEntry) = viewModelScope.launch { wordbook.delete(entry.id) }

    fun refine(entry: WordEntry, arabic: String, meaning: String, note: String) = viewModelScope.launch {
        if (arabic.isBlank()) return@launch
        wordbook.save(
            english = meaning,
            arabic = arabic,
            arabizi = entry.arabizi,
            dialectId = entry.dialectId,
            note = note,
        )
        if (arabic != entry.arabic) wordbook.delete(entry.id)
    }

    fun setFilter(value: String) = _ui.update { it.copy(filter = value) }

    fun daysUntil(entry: WordEntry): String {
        val diff = entry.dueAt - System.currentTimeMillis()
        return when {
            diff <= 0 -> "Due now"
            diff < DAY_MS -> "Due in ${(diff / HOUR_MS).coerceAtLeast(1)}h"
            else -> "Due in ${diff / DAY_MS}d"
        }
    }

    fun dialectOf(entry: WordEntry): Dialect = Dialect.fromId(entry.dialectId)

    private companion object {
        const val HOUR_MS = 60L * 60L * 1000L
        const val DAY_MS = 24L * HOUR_MS
    }
}
