package com.khaleejilens.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaleejilens.data.provider.ChatTurn
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.data.repository.ChatRepository
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.engine.ChatHistory
import com.khaleejilens.domain.engine.ChatMode
import com.khaleejilens.domain.engine.ChatPersona
import com.khaleejilens.domain.engine.ChatPersonas
import com.khaleejilens.domain.engine.DialectGuides
import com.khaleejilens.domain.engine.SpeechText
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

/** What the phone is reading right now: a chat line, or the dialect guide's sample. */
data class SpeakRequest(val token: String, val text: String, val languageTag: String)

data class ChatUiState(
    val lines: List<ChatLine> = emptyList(),
    val input: String = "",
    val sending: Boolean = false,
    val error: String? = null,
    val settings: AppSettings = AppSettings(),
    val needsKey: Boolean = false,
    val speaking: String? = null,
    val mode: ChatMode = ChatMode.ASSISTANT,
    val persona: ChatPersona = ChatPersonas.default,
    val hinting: Boolean = false,
    /** The "remove this chat?" sheet is up; nothing is deleted until it is confirmed. */
    val confirmingClear: Boolean = false,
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
    private var speakImpl: ((SpeakRequest, () -> Unit) -> Unit)? = null
    private var stopImpl: (() -> Unit)? = null

    /** The screen hands the ViewModel the platform voice; the ViewModel decides what to say. */
    fun bindPlatform(speak: (SpeakRequest, () -> Unit) -> Unit, stop: () -> Unit) {
        speakImpl = speak
        stopImpl = stop
    }

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _state.update {
                    it.copy(
                        settings = settings,
                        needsKey = !settings.hasKey,
                        mode = settings.chatMode,
                        persona = ChatPersonas.fromId(settings.chatPersona),
                    )
                }
            }
        }
        viewModelScope.launch {
            chat.hydrate()
            chat.session.collect { turns ->
                _state.update { current ->
                    if (current.sending || current.lines.matches(turns)) current
                    else current.copy(lines = turns.map { line(it) })
                }
            }
        }
    }

    private fun line(turn: ChatTurn) = ChatLine(nextId++, turn.fromUser, turn.text)

    /** Same words, same order: the screen already shows this, so its ids are kept. */
    private fun List<ChatLine>.matches(turns: List<ChatTurn>): Boolean =
        size == turns.size && indices.all { at ->
            !this[at].pending &&
                this[at].fromUser == turns[at].fromUser &&
                this[at].text == turns[at].text
        }

    fun onInputChanged(value: String) {
        _state.update { it.copy(input = value, error = null) }
    }

    fun suggest(text: String) {
        _state.update { it.copy(input = text, error = null) }
    }

    /** Asks first: the whole conversation, in memory and in the saved copy, is thrown away. */
    fun requestClear() {
        _state.update { it.copy(confirmingClear = true) }
    }

    fun dismissClear() {
        _state.update { it.copy(confirmingClear = false) }
    }

    fun confirmClear() {
        _state.update { it.copy(confirmingClear = false) }
        clear()
    }

    fun clear() {
        job?.cancel()
        stopImpl?.invoke()
        viewModelScope.launch { chat.clear() }
        _state.update {
            it.copy(
                lines = emptyList(),
                input = "",
                sending = false,
                error = null,
                speaking = null,
                hinting = false,
            )
        }
    }

    /** Removes one old message; the stored transcript is rewritten without it. */
    fun deleteLine(line: ChatLine) {
        if (_state.value.sending || line.pending) return
        val lines = _state.value.lines
        val at = lines.indexOfFirst { it.id == line.id }
        if (at < 0) return
        _state.update {
            it.copy(lines = lines.filterIndexed { index, _ -> index != at }, speaking = null)
        }
        val turns = lines.map { ChatTurn(it.fromUser, it.text) }
        viewModelScope.launch { chat.remember(ChatHistory.without(turns, at)) }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    /**
     * Assistant, free chat or roleplay. A new mode starts a clean transcript, and roleplay
     * opens with the character speaking first so the scene is live from the first tap.
     */
    fun chooseMode(mode: ChatMode) {
        if (mode == _state.value.mode) return
        job?.cancel()
        job = null
        viewModelScope.launch {
            runCatching { settingsRepo.setChatMode(mode) }
            chat.clear()
            _state.update {
                it.copy(lines = emptyList(), input = "", sending = false, error = null, mode = mode)
            }
            if (mode == ChatMode.ROLEPLAY) startScene()
        }
    }

    fun choosePersona(persona: ChatPersona) {
        if (persona.id == _state.value.persona.id) return
        job?.cancel()
        job = null
        viewModelScope.launch {
            runCatching { settingsRepo.setChatPersona(persona.id) }
            chat.clear()
            _state.update {
                it.copy(lines = emptyList(), input = "", sending = false, error = null, persona = persona)
            }
            if (_state.value.mode == ChatMode.ROLEPLAY) startScene()
        }
    }

    private fun startScene() {
        if (_state.value.mode != ChatMode.ROLEPLAY) return
        if (!_state.value.settings.hasKey) {
            _state.update { it.copy(needsKey = true) }
            return
        }
        val pendingId = nextId++
        _state.update {
            it.copy(
                lines = listOf(ChatLine(pendingId, fromUser = false, text = "", pending = true)),
                sending = true,
                error = null,
                needsKey = false,
            )
        }
        job = viewModelScope.launch {
            try {
                val opening = chat.openScene().orEmpty().trim()
                if (opening.isEmpty()) throw ProviderException("The scene did not start. Tap the character again or type first.")
                chat.remember(listOf(ChatTurn(fromUser = false, text = opening)))
                _state.update {
                    it.copy(lines = listOf(ChatLine(pendingId, fromUser = false, text = opening)), sending = false)
                }
                speakAnswer(pendingId, opening)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(lines = emptyList(), sending = false, error = messageOf(e)) }
            }
        }
    }

    /** "What do I say?" — one line the user could send next, dropped into the input box. */
    fun askHint() {
        val current = _state.value
        if (current.sending || current.hinting) return
        if (!current.settings.hasKey) {
            _state.update { it.copy(needsKey = true) }
            return
        }
        val history = current.lines.filterNot { it.pending }.map { ChatTurn(it.fromUser, it.text) }
        if (history.isEmpty() || history.last().fromUser) return
        _state.update { it.copy(hinting = true, error = null) }
        viewModelScope.launch {
            try {
                val hint = cleanHint(chat.suggestReply(history))
                _state.update {
                    it.copy(input = hint.ifBlank { it.input }, hinting = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(hinting = false, error = messageOf(e)) }
            }
        }
    }

    /** The model answers with one line, but a stray label or quote would look broken in the box. */
    private fun cleanHint(raw: String): String = raw
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()
        .trim('"', '“', '”', '«', '»', '-', '•', ' ')

    /** Reads every answer aloud while talking, so chat and roleplay feel like a real conversation. */
    fun toggleVoice() {
        val next = !_state.value.settings.chatVoice
        _state.update { it.copy(settings = it.settings.copy(chatVoice = next)) }
        viewModelScope.launch { runCatching { settingsRepo.setChatVoice(next) } }
        if (!next) stopSpeaking()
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
        val unchanged = current.targetLanguage == null && current.targetDialect == dialect
        if (!unchanged) {
            viewModelScope.launch {
                runCatching { settingsRepo.setDirection(current.sourceLanguage, language = null, dialect = dialect) }
            }
        }
        val guide = DialectGuides.of(dialect)
        speak(TOKEN_GUIDE, guide.spokenSample(), guide.voiceTag)
    }

    fun speakGuide() {
        val guide = DialectGuides.of(_state.value.settings.targetDialect)
        speak(TOKEN_GUIDE, guide.spokenSample(), guide.voiceTag)
    }

    fun speakLine(line: ChatLine) {
        if (_state.value.speaking == token(line)) {
            stopSpeaking()
            return
        }
        val guide = DialectGuides.of(_state.value.settings.targetDialect)
        val tag = if (guide.voiceTag.startsWith("en") && SpeechText.hasArabic(line.text)) "ar" else guide.voiceTag
        speak(token(line), line.text, tag)
    }

    fun stopSpeaking() {
        stopImpl?.invoke()
        _state.update { it.copy(speaking = null) }
    }

    /** "Tell me more about this dialect" — the same chat path, so it lands in the transcript. */
    fun askAbout() {
        send(DialectGuides.of(_state.value.settings.targetDialect).question())
    }

    private fun speak(spokenToken: String, text: String, languageTag: String) {
        val clean = SpeechText.spoken(text)
        if (clean.isBlank()) return
        val impl = speakImpl ?: return
        _state.update { it.copy(speaking = spokenToken) }
        impl(SpeakRequest(spokenToken, clean, languageTag)) { finishedSpeaking(spokenToken) }
    }

    private fun finishedSpeaking(spokenToken: String) {
        _state.update { if (it.speaking == spokenToken) it.copy(speaking = null) else it }
    }

    private fun token(line: ChatLine) = "line:${line.id}"

    private companion object {
        const val TOKEN_GUIDE = "guide"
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
                speakAnswer(pendingId, answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = messageOf(e)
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

    private fun speakAnswer(lineId: Long, text: String) {
        val settings = _state.value.settings
        if (!settings.chatVoice) return
        if (settings.chatMode == ChatMode.ASSISTANT) return
        val guide = DialectGuides.of(settings.targetDialect)
        val tag = if (guide.voiceTag.startsWith("en") && SpeechText.hasArabic(text)) "ar" else guide.voiceTag
        speak("line:$lineId", text, tag)
    }

    private fun messageOf(e: Exception): String =
        (e as? ProviderException)?.message?.takeIf { it.isNotBlank() }
            ?: e.message?.takeIf { it.isNotBlank() }
            ?: "The assistant did not answer. Try again or switch model in Settings."
}
