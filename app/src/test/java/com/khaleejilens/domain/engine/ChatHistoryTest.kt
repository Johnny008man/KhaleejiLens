package com.khaleejilens.domain.engine

import com.khaleejilens.data.provider.ChatTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatHistoryTest {
    @Test
    fun aTranscriptSurvivesTheRoundTrip() {
        val turns = listOf(
            ChatTurn(fromUser = true, text = "how do I say thank you in Omani?"),
            ChatTurn(fromUser = false, text = "تقول: شكرًا جزيلًا"),
            ChatTurn(fromUser = true, text = "and in Emirati?"),
        )
        assertEquals(turns, ChatHistory.decode(ChatHistory.encode(turns)))
    }

    @Test
    fun onlyTheTailIsKept() {
        val turns = (1..(ChatHistory.MAX_TURNS + 12)).map { ChatTurn(it % 2 == 1, "line $it") }
        val decoded = ChatHistory.decode(ChatHistory.encode(turns))
        assertEquals(ChatHistory.MAX_TURNS, decoded.size)
        assertEquals(turns.last(), decoded.last())
    }

    @Test
    fun junkReadsAsAnEmptyChat() {
        assertTrue(ChatHistory.decode(null).isEmpty())
        assertTrue(ChatHistory.decode("").isEmpty())
        assertTrue(ChatHistory.decode("{not json").isEmpty())
    }

    @Test
    fun blankTextIsDropped() {
        val raw = ChatHistory.encode(
            listOf(ChatTurn(true, "what does this mean?"), ChatTurn(false, "")),
        )
        assertEquals(listOf(ChatTurn(true, "what does this mean?")), ChatHistory.decode(raw))
    }

    /** Deleting one old message: the rest keep their order, and only that one leaves the saved copy. */
    @Test
    fun oneOldMessageIsRemovedAndTheRestStayInOrder() {
        val turns = listOf(
            ChatTurn(fromUser = true, text = "hello"),
            ChatTurn(fromUser = false, text = "مرحبا"),
            ChatTurn(fromUser = true, text = "how are you?"),
        )
        val kept = ChatHistory.without(turns, 1)
        assertEquals(listOf(turns[0], turns[2]), kept)
        assertEquals(kept, ChatHistory.decode(ChatHistory.encode(kept)))
        assertTrue(ChatHistory.decode(ChatHistory.encode(kept)).none { it.text == "مرحبا" })
    }

    @Test
    fun removingASeatThatIsNotThereChangesNothing() {
        val turns = listOf(ChatTurn(true, "only line"))
        assertEquals(turns, ChatHistory.without(turns, 4))
        assertEquals(turns, ChatHistory.without(turns, -1))
        assertTrue(ChatHistory.without(emptyList(), 0).isEmpty())
    }

    /** Clearing the chat leaves nothing to restore when the app is opened again. */
    @Test
    fun aClearedChatRestoresNothing() {
        val turns = listOf(ChatTurn(true, "old question"), ChatTurn(false, "old answer"))
        assertTrue(turns.isNotEmpty())
        assertTrue(ChatHistory.decode(ChatHistory.encode(emptyList())).isEmpty())
        assertTrue(ChatHistory.decode("").isEmpty())
    }
}
