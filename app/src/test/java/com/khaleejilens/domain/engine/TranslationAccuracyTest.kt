package com.khaleejilens.domain.engine

import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.TranslationRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationAccuracyTest {
    private val request = TranslationRequest(
        text = "Where is the airport?",
        target = Dialect.EMIRATI,
    )

    @Test
    fun theStoredIdRoundTripsAndAnUnknownValueFallsBackToBalanced() {
        assertEquals(TranslationAccuracy.BALANCED, TranslationAccuracy.fromId(null))
        assertEquals(TranslationAccuracy.BALANCED, TranslationAccuracy.fromId(""))
        assertEquals(TranslationAccuracy.BALANCED, TranslationAccuracy.fromId("turbo"))
        TranslationAccuracy.entries.forEach { assertEquals(it, TranslationAccuracy.fromId(it.id)) }
    }

    @Test
    fun theBudgetGrowsFromFastToMostAccurate() {
        val fast = TranslationAccuracy.FAST
        val balanced = TranslationAccuracy.BALANCED
        val accurate = TranslationAccuracy.ACCURATE
        assertTrue("fast must cost fewer tokens than balanced", fast.maxTokens < balanced.maxTokens)
        assertTrue("balanced must cost fewer tokens than accurate", balanced.maxTokens < accurate.maxTokens)
        assertTrue("accurate must sample colder than fast", accurate.temperature < fast.temperature)
    }

    @Test
    fun onlyMostAccurateAddsAReviewPass() {
        assertFalse(TranslationAccuracy.FAST.reviewsAnswer)
        assertFalse(TranslationAccuracy.BALANCED.reviewsAnswer)
        assertTrue(TranslationAccuracy.ACCURATE.reviewsAnswer)
    }

    @Test
    fun balancedChangesNothingInThePromptButTheOtherTwoDo() {
        assertEquals("", TranslationAccuracy.BALANCED.promptRule)
        val fast = PromptBuilder.system(request.copy(accuracy = TranslationAccuracy.FAST), emptyList(), emptyList())
        val balanced = PromptBuilder.system(request, emptyList(), emptyList())
        val accurate = PromptBuilder.system(request.copy(accuracy = TranslationAccuracy.ACCURATE), emptyList(), emptyList())
        assertTrue(fast.contains("TOKEN BUDGET — FAST"))
        assertTrue(accurate.contains("TOKEN BUDGET — MOST ACCURATE"))
        assertFalse(balanced.contains("TOKEN BUDGET"))
        assertTrue("the accuracy line must override the earlier counts", fast.contains("this line wins"))
        assertTrue("fast trims the word breakdown", fast.contains("at most 3 entries"))
        assertTrue("accurate widens the breakdown", accurate.contains("including prepositions with their English meanings"))
    }

    @Test
    fun theRequestBudgetComesFromTheAccuracySetting() {
        val setting = AppSettings(accuracy = TranslationAccuracy.ACCURATE)
        val config = setting.providerConfig("k")
        assertEquals(TranslationAccuracy.ACCURATE.temperature, config.temperature, 0.0001)
        assertEquals(TranslationAccuracy.ACCURATE.maxTokens, config.maxTokens)
    }

    @Test
    fun chatKeepsItsRoomyBudgetWhateverTheAccuracySettingIs() {
        val setting = AppSettings(accuracy = TranslationAccuracy.FAST)
        val chat = setting.chatConfig("k")
        assertTrue("fast translation must not shrink chat answers", chat.maxTokens > TranslationAccuracy.FAST.maxTokens)
        assertEquals(0.3, chat.temperature, 0.0001)
    }

    @Test
    fun theReviewPassReadsACorrectedAnswerOutOfFences() {
        val raw = """
            ```json
            {"primary": "وين المطار؟", "harakat": "وَيْن الْمَطَار؟", "arabizi": "wen el-mataar?",
             "confidence": "high", "issues": ["Fixed the preposition."]}
            ```
        """.trimIndent()
        val fix = ResultParser.parseReview(raw)
        assertNotNull(fix)
        assertEquals("وين المطار؟", fix!!.primary)
        assertEquals("wen el-mataar?", fix.arabizi)
        assertEquals("high", fix.confidence)
        assertEquals(listOf("Fixed the preposition."), fix.issues)
    }

    @Test
    fun aReviewThatIsNotJsonIsIgnored() {
        assertNull(ResultParser.parseReview("Looks fine to me."))
        assertNull(ResultParser.parseReview("""{"harakat": "وَيْن"}"""))
    }
}
