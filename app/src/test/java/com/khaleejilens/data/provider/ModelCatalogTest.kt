package com.khaleejilens.data.provider

import com.khaleejilens.ui.settings.filterModelEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {

    private val openRouterModels = """
        {"data":[
          {"id":"anthropic/claude-haiku-4.5","pricing":{"prompt":"0.000001","completion":"0.000005"}},
          {"id":"google/gemma-3-27b-it:free","pricing":{"prompt":"0","completion":"0"}},
          {"id":"openrouter/auto","pricing":{"prompt":"-1","completion":"-1"}},
          {"id":"meta-llama/llama-3.3-70b-instruct","pricing":{"prompt":"0","completion":"0","request":"0"}},
          {"id":"mystery/model"}
        ]}
    """.trimIndent()

    @Test
    fun openRouterListsEveryModelIdIncludingFreeAndRoutedOnes() {
        val catalog = ModelCatalogParser.openRouter(openRouterModels, keyJson = null)
        assertEquals(5, catalog.entries.size)
        assertTrue(catalog.ids.contains("anthropic/claude-haiku-4.5"))
        assertTrue(catalog.ids.contains("google/gemma-3-27b-it:free"))
        assertTrue(catalog.ids.contains("meta-llama/llama-3.3-70b-instruct"))
        assertTrue(catalog.ids.contains("openrouter/auto"))
        assertTrue(catalog.ids.contains("mystery/model"))
        assertEquals(catalog.ids.sorted(), catalog.ids)
    }

    @Test
    fun freeTierKeyCannotSpend() {
        val key = ModelCatalogParser.parseKey(
            """{"data":{"label":"test","limit":null,"usage":1.25,"limit_remaining":null,"is_free_tier":true}}""",
        )
        assertEquals(false, key?.canSpend)
        assertTrue(key!!.summary.contains("Free-tier key"))
        assertTrue(key.summary.contains("credit"))
    }

    @Test
    fun keyWithRemainingCreditCanSpend() {
        val key = ModelCatalogParser.parseKey(
            """{"data":{"label":"test","limit":10,"usage":2.5,"limit_remaining":7.5,"is_free_tier":false}}""",
        )
        assertEquals(true, key?.canSpend)
        assertTrue(key!!.summary.contains("7.50"))
    }

    @Test
    fun keyWithSettledLimitSaysItCannotSpend() {
        val key = ModelCatalogParser.parseKey(
            """{"data":{"limit":5,"usage":5,"limit_remaining":0,"is_free_tier":false}}""",
        )
        assertEquals(false, key?.canSpend)
    }

    @Test
    fun unreadableKeyJsonGivesNoCapability() {
        assertNull(ModelCatalogParser.parseKey("not json"))
    }

    @Test
    fun geminiCatalogKeepsChatModelsOnly() {
        val catalog = ModelCatalogParser.gemini(
            """
            {"models":[
              {"name":"models/gemini-2.5-flash","supportedGenerationMethods":["generateContent","countTokens"]},
              {"name":"models/text-embedding-004","supportedGenerationMethods":["embedContent"]},
              {"name":"models/gemini-embedding-001","supportedGenerationMethods":["generateContent"]},
              {"name":"models/gemini-3-pro-preview","supportedGenerationMethods":["generateContent"]}
            ]}
            """.trimIndent(),
        )
        assertEquals(
            listOf("gemini-2.5-flash", "gemini-3-pro-preview"),
            catalog.ids,
        )
    }

    @Test
    fun curatedStarterModelsAreListedForEveryProvider() {
        val catalog = ModelCatalogParser.curated(ProviderKind.GEMINI)
        assertEquals(ProviderKind.GEMINI.starterModels, catalog.ids)
    }

    @Test
    fun searchFindsModelsByName() {
        val entries = listOf(
            ModelEntry("anthropic/claude-fable-5"),
            ModelEntry("anthropic/claude-haiku-4.5:free"),
            ModelEntry("openai/gpt-5-mini"),
        )
        val shown = filterModelEntries(entries, "claude free")
        assertEquals(listOf("anthropic/claude-haiku-4.5:free"), shown.map { it.id })
        assertFalse(filterModelEntries(entries, "").isEmpty())
    }

    @Test
    fun idsOnlyVendorsGetRealIdsAndNoInventedRows() {
        val catalog = ModelCatalogParser.openAi(
            """{"data":[{"id":"gpt-4o-mini"},{"id":"text-embedding-3-small"}]}""",
        )
        assertEquals(listOf("gpt-4o-mini"), catalog.ids)
    }
}
