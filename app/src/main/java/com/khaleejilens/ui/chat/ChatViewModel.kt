package com.khaleejilens.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaleejilens.data.provider.ChatTurn
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.data.repository.ChatRepository
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.model.Dialect
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatLine(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val pending: Boolean = false,
)

data class ChatUiState(
    val lines: List<ChatLine> = emptyList(),
    val input: String = "",
    val sending: Boolean = false,
    val error: String? = null,
    val settings: AppSettings = AppSettings(),
    val needsKey: Boolean = false,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chat: ChatRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var nextId = 1L
    private var job: Job? = null

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _state.update { it.copy(settings = settings, needsKey = !settings.hasKey) }
            }
        }
        viewModelScope.launch {
            chat.hydrate()
            chat.session.collect { turns ->
                _state.update { current ->
                    if (current.sending) current
                    else current.copy(lines = turns.map { line(it) })
                }
            }
        }
    }

    private fun line(turn: ChatTurn) = ChatLine(nextId++, turn.fromUser, turn.text)

    fun onInputChanged(value: String) {
        _state.update { it.copy(input = value, error = null) }
    }

    fun suggest(text: String) {
        _state.update { it.copy(input = text, error = null) }
    }

    fun clear() {
        job?.cancel()
        viewModelScope.launch { chat.clear() }
        _state.update { it.copy(lines = emptyList(), input = "", sending = false, error = null) }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    /** Switching the company from inside the chat keeps the conversation; only the key changes. */
    fun chooseProvider(kind: ProviderKind) {
        if (kind == _state.value.settings.provider) return
        viewModelScope.launch {
            runCatching { settingsRepo.setProvider(kind) }
        }
    }

    /** The dialect the assistant speaks in. It also moves the Translate target, so both agree. */
    fun chooseDialect(dialect: Dialect) {
        val current = _state.value.settings
        if (current.targetLanguage == null && current.targetDialect == dialect) return
        viewModelScope.launch {
            runCatching { settingsRepo.setDirection(current.sourceLanguage, language = null, dialect = dialect) }
        }
    }

    fun send(text: String = _state.value.input) {
        val prompt = text.trim()
        if (prompt.isEmpty() || _state.value.sending) return
        if (!_state.value.settings.hasKey) {
            _state.update { it.copy(needsKey = true) }
            return
        }
        val history = _state.value.lines.filterNot { it.pending }.map { ChatTurn(it.fromUser, it.text) } +
            ChatTurn(fromUser = true, text = prompt)
        val pendingId = nextId++
        _state.update {
            it.copy(
                lines = it.lines + ChatLine(nextId++, fromUser = true, text = prompt) +
                    ChatLine(pendingId, fromUser = false, text = "", pending = true),
                input = "",
                sending = true,
                error = null,
                needsKey = false,
            )
        }
        dispatch(history, pendingId, remember = true)
    }

    /** Send the last question again after a failure, without adding a second copy of it. */
    fun retry() {
        if (_state.value.sending) return
        if (!_state.value.settings.hasKey) {
            _state.update { it.copy(needsKey = true) }
            return
        }
        val history = _state.value.lines.filterNot { it.pending }.map { ChatTurn(it.fromUser, it.text) }
        if (history.isEmpty() || !history.last().fromUser) return
        val pendingId = nextId++
        _state.update {
            it.copy(
                lines = it.lines + ChatLine(pendingId, fromUser = false, text = "", pending = true),
                sending = true,
                error = null,
            )
        }
        dispatch(history, pendingId, remember = false)
    }

    /** Ends a slow request; the question stays in the transcript so it can be retried. */
    fun stop() {
        job?.cancel()
        job = null
        _state.update { state ->
            state.copy(lines = state.lines.filterNot { it.pending }, sending = false)
        }
    }

    private fun dispatch(history: List<ChatTurn>, pendingId: Long, remember: Boolean) {
        job = viewModelScope.launch {
            if (remember) runCatching { chat.remember(history) }
            try {
                val answer = chat.reply(history).trim()
                if (answer.isEmpty()) throw ProviderException("The assistant sent an empty answer. Try again.")
                chat.remember(history + ChatTurn(fromUser = false, text = answer))
                _state.update { state ->
                    state.copy(
                        lines = state.lines.map {
                            if (it.id == pendingId) it.copy(text = answer, pending = false) else it
                        },
                        sending = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = (e as? ProviderException)?.message?.takeIf { it.isNotBlank() }
                    ?: e.message?.takeIf { it.isNotBlank() }
                    ?: "The assistant did not answer. Try again or switch model in Settings."
                _state.update { state ->
                    state.copy(
                        lines = state.lines.filterNot { it.id == pendingId },
                        sending = false,
                        error = message,
                    )
                }
            }
        }
    }
}
