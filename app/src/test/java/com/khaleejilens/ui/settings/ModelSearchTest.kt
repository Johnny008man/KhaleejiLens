package com.khaleejilens.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelSearchTest {

    private val catalog = listOf(
        "anthropic/claude-sonnet-4.5",
        "anthropic/claude-opus-4",
        "google/gemini-2.5-flash",
        "openai/gpt-4o-mini",
        "openai/gpt-4.1",
        "meta-llama/llama-3.3-70b",
    )

    @Test
    fun aBlankQueryKeepsEveryModel() {
        assertEquals(catalog, filterModels(catalog, ""))
        assertEquals(catalog, filterModels(catalog, "   "))
    }

    @Test
    fun matchingIsCaseInsensitiveAndPartial() {
        assertEquals(listOf("google/gemini-2.5-flash"), filterModels(catalog, "FLASH"))
        assertEquals(listOf("openai/gpt-4.1"), filterModels(catalog, "4.1"))
    }

    @Test
    fun hyphensAndSlashesInTheIdDoNotStopAMatch() {
        assertEquals(
            listOf("anthropic/claude-sonnet-4.5"),
            filterModels(catalog, "claude sonnet"),
        )
        assertEquals(
            listOf("openai/gpt-4o-mini"),
            filterModels(catalog, "gpt 4o"),
        )
    }

    @Test
    fun tokensCanComeInAnyOrder() {
        assertEquals(
            listOf("anthropic/claude-sonnet-4.5"),
            filterModels(catalog, "sonnet claude"),
        )
    }

    @Test
    fun anUnknownQueryMatchesNothing() {
        assertEquals(emptyList<String>(), filterModels(catalog, "mistral"))
    }
}
