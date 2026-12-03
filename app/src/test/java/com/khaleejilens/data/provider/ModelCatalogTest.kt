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
    fun openRouterPriceListDecidesEachBadge() {
        val catalog = ModelCatalogParser.openRouter(openRouterModels, keyJson = null)
        assertEquals(ModelBadge.PAID, catalog.badgeFor("anthropic/claude-haiku-4.5"))
        assertEquals(ModelBadge.FREE, catalog.badgeFor("google/gemma-3-27b-it:free"))
        assertEquals(ModelBadge.FREE, catalog.badgeFor("meta-llama/llama-3.3-70b-instruct"))
        assertEquals(ModelBadge.PAID, catalog.badgeFor("openrouter/auto"))
        assertEquals(ModelBadge.UNKNOWN, catalog.badgeFor("mystery/model"))
        assertEquals(5, catalog.entries.size)
    }

    @Test
    fun catalogCountsFreeAndPaidRows() {
        val catalog = ModelCatalogParser.openRouter(openRouterModels, keyJson = null)
        assertEquals(2, catalog.freeCount)
        assertEquals(2, catalog.paidCount)
        assertTrue(catalog.ids.contains("anthropic/claude-haiku-4.5"))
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
        assertTrue(catalog.entries.all { it.badge == ModelBadge.UNKNOWN })
    }

    @Test
    fun curatedStarterModelsCarryFreeTierBadge() {
        val catalog = ModelCatalogParser.curated(ProviderKind.GEMINI)
        assertTrue(catalog.entries.isNotEmpty())
        assertTrue(catalog.entries.all { it.badge == ModelBadge.FREE_TIER })
    }

    @Test
    fun searchKeepsEachRowsBadge() {
        val entries = listOf(
            ModelEntry("anthropic/claude-fable-5", ModelBadge.PAID),
            ModelEntry("anthropic/claude-haiku-4.5:free", ModelBadge.FREE),
            ModelEntry("openai/gpt-5-mini", ModelBadge.PAID),
        )
        val shown = filterModelEntries(entries, "claude free")
        assertEquals(listOf("anthropic/claude-haiku-4.5:free"), shown.map { it.id })
        assertEquals(ModelBadge.FREE, shown.single().badge)
        assertFalse(filterModelEntries(entries, "").isEmpty())
    }

    @Test
    fun idsOnlyVendorsGetRealIdsAndNoInventedPrice() {
        val catalog = ModelCatalogParser.openAi(
            """{"data":[{"id":"gpt-4o-mini"},{"id":"text-embedding-3-small"}]}""",
        )
        assertEquals(listOf("gpt-4o-mini"), catalog.ids)
        assertEquals(ModelBadge.UNKNOWN, catalog.badgeFor("gpt-4o-mini"))
    }
}
