package com.khaleejilens.data.repository

import com.khaleejilens.data.provider.ChatTurn
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.provider.ProviderRegistry
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.engine.ChatHistory
import com.khaleejilens.domain.engine.ChatMode
import com.khaleejilens.domain.engine.ChatPersonas
import com.khaleejilens.domain.engine.ChatPrompt
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/** The chat box talks to whichever company is selected in Settings, with that company's key. */
@Singleton
class ChatRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val providers: ProviderRegistry,
) {
    /** Kept in memory so switching tabs does not wipe the conversation. */
    private val _session = kotlinx.coroutines.flow.MutableStateFlow<List<ChatTurn>>(emptyList())
    val session: kotlinx.coroutines.flow.StateFlow<List<ChatTurn>> = _session

    @Volatile
    private var hydrated = false

    /** Reads the saved transcript once per process, so the chat survives the app being closed. */
    suspend fun hydrate() {
        if (hydrated) return
        hydrated = true
        if (_session.value.isEmpty()) {
            _session.value = ChatHistory.decode(settings.chatTranscript())
        }
    }

    suspend fun remember(turns: List<ChatTurn>) {
        val kept = ChatHistory.trimmed(turns)
        _session.value = kept
        settings.saveChatTranscript(ChatHistory.encode(kept))
    }

    suspend fun clear() {
        _session.value = emptyList()
        settings.clearChatTranscript()
    }

    suspend fun reply(history: List<ChatTurn>): String {
        val current = settings.current()
        val persona = ChatPersonas.fromId(current.chatPersona)
        return ask(current, ChatPrompt.system(current, current.chatMode, persona), history)
    }

    /** The character's opening line for a new roleplay scene. */
    suspend fun openScene(): String? {
        val current = settings.current()
        if (current.chatMode != ChatMode.ROLEPLAY) return null
        val persona = ChatPersonas.fromId(current.chatPersona)
        val starter = listOf(ChatTurn(true, ChatPrompt.sceneStarter(current, persona)))
        return ask(current, ChatPrompt.system(current, ChatMode.ROLEPLAY, persona), starter)
    }

    /** One line the user could say next, for the "What do I say?" button. */
    suspend fun suggestReply(history: List<ChatTurn>): String {
        val current = settings.current()
        val persona = ChatPersonas.fromId(current.chatPersona)
        val hidden = history.takeLast(8) + ChatTurn(
            true,
            ChatPrompt.replyHint(current, current.chatMode, persona),
        )
        return ask(current, ChatPrompt.system(current, current.chatMode, persona), hidden)
    }

    private suspend fun ask(
        current: AppSettings,
        system: String,
        history: List<ChatTurn>,
    ): String {
        if (!current.hasKey) {
            throw ProviderException("Add an API key in Settings, then the chat can answer.")
        }
        val key = settings.readKey(current.provider)
        if (key.isBlank()) {
            throw ProviderException("Add an API key in Settings, then the chat can answer.")
        }
        val config = current.providerConfig(key)
        return try {
            providers.chat(config, system, history)
        } catch (e: CancellationException) {
            throw e
        }
    }
}
