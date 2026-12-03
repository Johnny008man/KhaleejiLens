package com.khaleejilens.data.provider

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiBodiesTest {

    private val providers = HttpProviders()

    private fun config(model: String) =
        ProviderConfig(kind = ProviderKind.GEMINI, apiKey = "test-key", model = model)

    private fun bodies(model: String) = providers.geminiBodies(config(model), "SYSTEM PROMPT", "hi")

    private fun JsonObject.generation() = getValue("generationConfig").jsonObject

    private fun JsonObject.userText(): String =
        getValue("contents").jsonArray.first().jsonObject
            .getValue("parts").jsonArray.first().jsonObject
            .getValue("text").jsonPrimitive.content

    @Test
    fun `flash starts with temperature and a zero thinking budget`() {
        val first = bodies("gemini-flash-lite-latest").first().generation()
        assertEquals(0.3, first.getValue("temperature").jsonPrimitive.content.toDouble(), 1e-9)
        assertEquals(0, first.getValue("thinkingConfig").jsonObject.getValue("thinkingBudget").jsonPrimitive.int)
    }

    @Test
    fun `second stage drops temperature but keeps the thinking budget`() {
        val second = bodies("gemini-flash-latest")[1].generation()
        assertNull(second["temperature"])
        assertTrue(second.containsKey("thinkingConfig"))
    }

    @Test
    fun `third stage swaps the budget for a thinking level`() {
        val third = bodies("gemini-3-flash")[2].generation()
        assertNull(third["temperature"])
        assertEquals("low", third.getValue("thinkingConfig").jsonObject.getValue("thinkingLevel").jsonPrimitive.content)
    }

    @Test
    fun `fourth stage sends no thinking knob at all`() {
        val fourth = bodies("gemini-flash-latest")[3].generation()
        assertFalse(fourth.containsKey("thinkingConfig"))
    }

    @Test
    fun `final stage folds the system prompt in and leaves JSON mode`() {
        val last = bodies("gemma-4-31b-it").last()
        assertFalse(last.containsKey("systemInstruction"))
        assertNull(last.generation()["responseMimeType"])
        assertTrue(last.userText().contains("SYSTEM PROMPT"))
        assertTrue(last.userText().endsWith("hi"))
    }

    @Test
    fun `pro models never send a thinking budget`() {
        val first = bodies("gemini-pro-latest").first().generation()
        assertFalse(first.containsKey("thinkingConfig"))
        assertTrue(first.containsKey("temperature"))
    }

    @Test
    fun `every stage keeps the output cap and a single user turn`() {
        for (body in bodies("gemini-flash-latest")) {
            assertEquals(2048, body.generation().getValue("maxOutputTokens").jsonPrimitive.int)
            assertEquals(1, body.getValue("contents").jsonArray.size)
            assertFalse(body.getValue("contents").jsonArray.first().jsonObject.getValue("parts").jsonArray.isEmpty())
        }
    }

    @Test
    fun `stages are ordered from fullest to most compatible`() {
        val stages = bodies("gemini-flash-latest").map { body ->
            listOf(
                body.generation().containsKey("temperature"),
                body.generation().containsKey("thinkingConfig"),
                body.generation().containsKey("responseMimeType"),
                body.containsKey("systemInstruction"),
            )
        }
        assertEquals(5, stages.size)
        assertEquals(listOf(true, true, true, true), stages.first())
        assertEquals(listOf(false, false, false, false), stages.last())
        val dropped = stages.zipWithNext().count { (a, b) -> b.count { it } < a.count { it } }
        assertTrue("each stage must remove at least one knob", dropped >= 3)
    }

    @Test
    fun `thought parts are not treated as answer text`() {
        val text = providers.geminiAnswerText(
            kotlinx.serialization.json.Json.parseToJsonElement(
                """{"candidates":[{"content":{"parts":[{"text":"hidden","thought":true},{"text":"مرحبا"}]}}]}""",
            ).jsonObject,
        )
        assertEquals("مرحبا", text)
    }
}
