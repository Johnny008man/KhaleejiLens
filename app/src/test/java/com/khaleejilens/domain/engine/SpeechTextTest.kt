package com.khaleejilens.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextTest {

    @Test
    fun markdownMarkersAreNotReadAloud() {
        val spoken = SpeechText.spoken("**مرحبا** بك، `شحالك`؟")
        assertEquals("مرحبا بك، شحالك؟", spoken)
    }

    @Test
    fun codeBlocksAndLinksBecomePlainWords() {
        val text = """
            Try this:
            ```
            val x = 1
            ```
            See [the docs](https://example.com) for more.
        """.trimIndent()
        val spoken = SpeechText.spoken(text)
        assertFalse("code fence removed", spoken.contains("```"))
        assertFalse("url removed", spoken.contains("https://"))
        assertTrue("link text kept", spoken.contains("the docs"))
    }

    @Test
    fun bulletsAndPipeTablesAreFlattened() {
        val spoken = SpeechText.spoken("- وايد زين\n- صج؟\n| a | b |")
        assertEquals("وايد زين صج؟ a b", spoken)
    }

    @Test
    fun longReplyIsCutAtTheLastSentenceBoundary() {
        val sentence = "شحالك؟ بخير الحمد لله. "
        val long = sentence.repeat(80)
        val spoken = SpeechText.spoken(long, maxChars = 120)
        assertTrue("stays inside the cap", spoken.length <= 120)
        assertTrue("ends on a sentence", spoken.endsWith(".") || spoken.endsWith("؟"))
    }

    @Test
    fun shortReplyKeepsAllOfItsWords() {
        val spoken = SpeechText.spoken("شحالك؟")
        assertEquals("شحالك؟", spoken)
    }

    @Test
    fun arabicDetectionPicksTheVoice() {
        assertTrue(SpeechText.hasArabic("شحالك؟"))
        assertTrue(SpeechText.hasArabic("Say شحالك to a friend"))
        assertFalse(SpeechText.hasArabic("Hi, how's it going?"))
    }
}
