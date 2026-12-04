package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.Dialect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialectGuideTest {

    private val arabicRange = '\u0600'..'\u06FF'

    @Test
    fun everyDialectHasAGuide() {
        Dialect.entries.forEach { dialect ->
            val guide = DialectGuides.of(dialect)
            assertEquals("guide for $dialect belongs to $dialect", dialect, guide.dialect)
        }
    }

    @Test
    fun everyGuideCarriesAGreetingAReplyPhrasesAndTips() {
        Dialect.entries.forEach { dialect ->
            val guide = DialectGuides.of(dialect)
            assertTrue("$dialect country", guide.country.isNotBlank())
            assertTrue("$dialect greeting", guide.greeting.arabic.isNotBlank() && guide.greeting.english.isNotBlank())
            assertTrue("$dialect reply", guide.reply.arabic.isNotBlank() && guide.reply.english.isNotBlank())
            assertTrue("$dialect phrases", guide.phrases.size >= 3)
            assertTrue("$dialect tips", guide.tips.size >= 2)
            assertTrue("$dialect tip text", guide.tips.all { it.length > 30 })
        }
    }

    @Test
    fun arabicDialectsUseArabicScriptAndAnArabicVoice() {
        Dialect.entries.filter { it != Dialect.ENGLISH }.forEach { dialect ->
            val guide = DialectGuides.of(dialect)
            assertTrue("$dialect greeting in Arabic", guide.greeting.arabic.any { it in arabicRange })
            assertTrue("$dialect reply in Arabic", guide.reply.arabic.any { it in arabicRange })
            assertTrue("$dialect phrase script", guide.phrases.all { phrase -> phrase.arabic.any { it in arabicRange } })
            assertTrue("$dialect voice is Arabic", guide.voiceTag.startsWith("ar"))
        }
        assertTrue("English voice", DialectGuides.of(Dialect.ENGLISH).voiceTag.startsWith("en"))
    }

    @Test
    fun spokenSampleReadsTheHelloAndTheReply() {
        val guide = DialectGuides.of(Dialect.EMIRATI)
        val sample = guide.spokenSample()
        assertTrue(sample.contains(guide.greeting.arabic))
        assertTrue(sample.contains(guide.reply.arabic))
    }

    @Test
    fun questionNamesTheDialectAndItsCountry() {
        Dialect.entries.forEach { dialect ->
            val guide = DialectGuides.of(dialect)
            val question = guide.question()
            assertTrue("$dialect named", question.contains(dialect.labelEn))
            assertTrue("$dialect country named", question.contains(guide.country))
            assertFalse("$dialect keeps arabizi ask", question.isBlank())
        }
    }
}
