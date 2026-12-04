package com.khaleejilens.data.repository

import com.khaleejilens.data.provider.ChatTurn
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.provider.ProviderRegistry
import com.khaleejilens.data.settings.SettingsRepository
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

    fun remember(turns: List<ChatTurn>) {
        _session.value = turns
    }

    fun clear() {
        _session.value = emptyList()
    }

    suspend fun reply(history: List<ChatTurn>): String {
        val current = settings.current()
        if (!current.hasKey) {
            throw ProviderException("Add an API key in Settings, then the chat can answer.")
        }
        val key = settings.readKey(current.provider)
        if (key.isBlank()) {
            throw ProviderException("Add an API key in Settings, then the chat can answer.")
        }
        val config = current.providerConfig(key)
        return try {
            providers.chat(config, ChatPrompt.system(current), history)
        } catch (e: CancellationException) {
            throw e
        }
    }
}
