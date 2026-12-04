package com.khaleejilens.domain.engine

import com.khaleejilens.data.provider.ChatTurn
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The chat transcript as one string in the settings store. Only the tail is kept: a long
 * conversation costs tokens on every send, and the last [MAX_TURNS] messages are the ones a
 * follow-up question actually needs.
 */
object ChatHistory {
    const val MAX_TURNS = 40

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class Wire(val fromUser: Boolean, val text: String)

    fun trimmed(turns: List<ChatTurn>): List<ChatTurn> = turns.takeLast(MAX_TURNS)

    /** One old message removed from the transcript; a seat that is gone leaves the rest alone. */
    fun without(turns: List<ChatTurn>, index: Int): List<ChatTurn> =
        if (index !in turns.indices) turns else turns.filterIndexed { at, _ -> at != index }

    fun encode(turns: List<ChatTurn>): String =
        json.encodeToString(
            ListSerializer(Wire.serializer()),
            trimmed(turns).map { Wire(it.fromUser, it.text) },
        )

    /** A transcript written by an older build or half-saved is dropped, never shown as junk. */
    fun decode(raw: String?): List<ChatTurn> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString<List<Wire>>(raw)
                .filter { it.text.isNotBlank() }
                .map { ChatTurn(fromUser = it.fromUser, text = it.text) }
                .let(::trimmed)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
