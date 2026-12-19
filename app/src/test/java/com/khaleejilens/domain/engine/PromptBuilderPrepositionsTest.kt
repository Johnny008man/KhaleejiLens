package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.domain.model.TranslationRequest
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderPrepositionsTest {
    private val request = TranslationRequest(
        text = "I can only speak Arabic fluently to communicate.",
        target = Dialect.EMIRATI,
    )

    @Test
    fun theGulfPromptAsksForPrepositionsWithMeanings() {
        val prompt = PromptBuilder.system(request, emptyList(), emptyList())
        assertTrue(prompt.contains("WORD BREAKDOWN"))
        assertTrue(prompt.contains("list every word including prepositions"))
        assertTrue(prompt.contains("meaning in / about, pos preposition"))
        assertTrue(PromptBuilder.JSON_SCHEMA.contains("\"pos\": \"noun|verb|adjective|particle|phrase|preposition\""))
        assertTrue(PromptBuilder.JSON_SCHEMA.contains("with its English meaning (e.g. في = in / about)"))
    }

    @Test
    fun theWorldPromptAlsoAsksForPrepositionsWithMeanings() {
        val worldRequest = request.copy(targetLanguage = Languages.fromId("en"))
        val prompt = PromptBuilder.system(worldRequest, emptyList(), emptyList())
        assertTrue(prompt.contains("WORD BREAKDOWN"))
        assertTrue(prompt.contains("list every word including prepositions"))
        assertTrue(PromptBuilder.WORLD_SCHEMA.contains("\"pos\": \"noun|verb|adjective|particle|phrase|preposition\""))
        assertTrue(PromptBuilder.WORLD_SCHEMA.contains("with its English meaning (e.g. في = in / about)"))
    }
}
