package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.TranslationVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultParserAlternativesTest {

    @Test
    fun `reads tier arabizi and note from the model's own keys`() {
        val raw = """
            {"alternatives":[
              {"text":"باغي أروح السوق تو","arabizi":"baghi arooh alsouq taw","tier":"local","note":"to a friend"},
              {"translation":"أريد أذهب السوق الآن","roman":"oreed adhhab","label":"polite","when":"to an elder"}
            ]}
        """.trimIndent()

        val variants = ResultParser.parseAlternatives(raw, primary = "أبغى أروح السوق الحين")

        assertEquals(2, variants.size)
        assertEquals("باغي أروح السوق تو", variants[0].text)
        assertEquals("baghi arooh alsouq taw", variants[0].arabizi)
        assertEquals(TranslationVariant.LOCAL, variants[0].tier)
        assertEquals("to a friend", variants[0].note)
        assertEquals(TranslationVariant.POLITE, variants[1].tier)
        assertEquals("to an elder", variants[1].note)
    }

    @Test
    fun `folds loose labels onto the tier ladder`() {
        assertEquals(TranslationVariant.PRO, ResultParser.normalizeTier("Advanced / idiomatic"))
        assertEquals(TranslationVariant.POLITE, ResultParser.normalizeTier("polite (to an elder)"))
        assertEquals(TranslationVariant.CLASSIC, ResultParser.normalizeTier("literary MSA"))
        assertEquals(TranslationVariant.SLANG, ResultParser.normalizeTier("street slang"))
        assertEquals(TranslationVariant.LOCAL, ResultParser.normalizeTier("Omani local"))
        assertEquals("", ResultParser.normalizeTier(""))
    }

    @Test
    fun `drops the primary and duplicate rows`() {
        val raw = """
            {"alternatives":[
              {"text":"ما فهمت وش قلت","tier":"standard"},
              {"text":"ما فهمت وش قلت.","tier":"local"},
              {"text":"ما فهمتُ وش قلتَ","tier":"pro"}
            ]}
        """.trimIndent()

        val variants = ResultParser.parseAlternatives(raw, primary = "ما فهمت وش قلت")

        assertEquals(0, variants.size)
    }

    @Test
    fun `accepts bare strings and caps the list`() {
        val rows = (1..12).joinToString(",") { "\"بديل $it\"" }
        val variants = ResultParser.parseAlternatives("{\"variants\":[$rows]}", primary = "")

        assertEquals(8, variants.size)
        assertEquals("", variants[0].tier)
        assertTrue(variants.all { it.note.isBlank() })
    }

    @Test
    fun `unanchored json still yields rows`() {
        val raw = "Here you go:\n{\"moreTranslations\":[{\"text\":\"زين\",\"kind\":\"pro\"}]}\nThanks"

        val variants = ResultParser.parseAlternatives(raw, primary = "طيب")

        assertEquals(1, variants.size)
        assertEquals(TranslationVariant.PRO, variants[0].tier)
    }
}
