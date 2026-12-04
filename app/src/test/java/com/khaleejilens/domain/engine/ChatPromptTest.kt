package com.khaleejilens.domain.engine

import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Languages
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPromptTest {
    private val settings = AppSettings()

    @Test
    fun everyGulfDialectIsNamedInThePrompt() {
        val prompt = ChatPrompt.system(settings)
        Dialect.gulf.forEach { dialect ->
            assertTrue("${dialect.id} is missing from the chat prompt", prompt.contains(dialect.labelEn))
        }
    }

    @Test
    fun thePromptQuotesTheShippedLanguageCount() {
        val prompt = ChatPrompt.system(settings)
        assertTrue(
            "the prompt must state the real catalogue size",
            prompt.contains("World languages it handles: ${Languages.all.size}"),
        )
    }

    @Test
    fun thePromptFollowsTheUsersCurrentTarget() {
        val omani = AppSettings(targetDialect = Dialect.OMANI)
        val prompt = ChatPrompt.system(omani)
        assertTrue("the target dialect should be named", prompt.contains(Dialect.OMANI.labelEn))
    }
}
