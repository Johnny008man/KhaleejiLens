package com.khaleejilens.domain.engine

import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.domain.model.Dialect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatModeTest {
    private val settings = AppSettings(targetDialect = Dialect.OMANI)

    @Test
    fun anUnknownModeIdFallsBackToTheAssistant() {
        assertEquals(ChatMode.ASSISTANT, ChatMode.fromId(null))
        assertEquals(ChatMode.ASSISTANT, ChatMode.fromId(""))
        assertEquals(ChatMode.ASSISTANT, ChatMode.fromId("translation"))
        ChatMode.entries.forEach { assertEquals(it, ChatMode.fromId(it.id)) }
    }

    @Test
    fun everyPersonaIsCompleteAndUnique() {
        val ids = ChatPersonas.all.map { it.id }
        assertEquals("persona ids must be unique", ids.size, ids.toSet().size)
        ChatPersonas.all.forEach { persona ->
            assertTrue("${persona.id} needs an English label", persona.labelEn.isNotBlank())
            assertTrue("${persona.id} needs an Arabic label", persona.labelAr.isNotBlank())
            assertTrue("${persona.id} needs a role for the prompt", persona.roleEn.isNotBlank())
        }
        assertEquals(ChatPersonas.default, ChatPersonas.fromId(null))
        assertEquals(ChatPersonas.all[2], ChatPersonas.fromId(ChatPersonas.all[2].id))
    }

    @Test
    fun freeChatKeepsTheConversationGoingInTheChosenDialect() {
        val prompt = ChatPrompt.system(settings, ChatMode.CHAT)
        assertTrue(prompt.contains("free-chat mode"))
        assertTrue(prompt.contains("Answer in ${Dialect.OMANI.labelEn}"))
        assertTrue("free chat must invite the next line", prompt.contains("end nearly every message with a question"))
        assertTrue("free chat must be endless", prompt.contains("Keep the conversation going"))
        assertFalse("free chat is not the language assistant", prompt.contains("How to answer:"))
    }

    @Test
    fun roleplayStaysInCharacterWithTheChosenPersona() {
        val persona = ChatPersonas.fromId("taxi")
        val prompt = ChatPrompt.system(settings, ChatMode.ROLEPLAY, persona)
        assertTrue(prompt.contains(persona.labelEn))
        assertTrue(prompt.contains(persona.roleEn))
        assertTrue(prompt.contains("Answer in ${Dialect.OMANI.labelEn}"))
        assertTrue(prompt.contains("Never break character"))
        assertTrue("roleplay must hand the turn back", prompt.contains("gives them something to reply to"))
    }

    @Test
    fun theSceneStarterNamesThePersonaAndDialect() {
        val persona = ChatPersonas.fromId("host")
        val starter = ChatPrompt.sceneStarter(settings, persona)
        assertTrue(starter.contains(persona.labelEn))
        assertTrue(starter.contains("${Dialect.OMANI.labelEn} dialect"))
        assertTrue(starter.contains("question for me"))
    }

    @Test
    fun theReplyHintAsksForOneLineAsTheUser() {
        val prompt = ChatPrompt.replyHint(settings, ChatMode.ROLEPLAY, ChatPersonas.fromId("stranger"))
        assertTrue(prompt.contains("as me, not as you"))
        assertTrue(prompt.contains("${Dialect.OMANI.labelEn} dialect"))
        assertTrue(prompt.contains("only my line"))
        assertTrue(prompt.contains("no options"))
    }

    @Test
    fun theAssistantModeIsTheUnchangedAssistantPrompt() {
        assertEquals(ChatPrompt.system(settings), ChatPrompt.system(settings, ChatMode.ASSISTANT))
        assertTrue(ChatPrompt.system(settings, ChatMode.ASSISTANT).contains("KhaleejiLens Assistant"))
    }
}
