package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.domain.model.SourceLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bubble's pair must flip both ways and always name a real target. */
class QuickDirectionTest {

    private val english = Languages.fromId("en")!!

    @Test
    fun languageIntoDialectFlipsBackToDialectIntoLanguage() {
        val start = QuickDirection(source = SourceLanguage.of(english), dialect = Dialect.HEJAZI)
        val flipped = start.swapped()

        assertEquals(SourceLanguage.Kind.DIALECT, flipped.source.kind)
        assertEquals("d:hejazi", flipped.source.id)
        assertEquals("l:en", flipped.targetKey)
        assertEquals("English", flipped.targetLabel)
    }

    @Test
    fun dialectIntoLanguageFlipsBack() {
        val start = QuickDirection(source = SourceLanguage.of(Dialect.KUWAITI), dialect = Dialect.EMIRATI)
            .toward(english)
        val flipped = start.swapped()

        assertEquals(SourceLanguage.Kind.LANGUAGE, flipped.source.kind)
        assertEquals("en", flipped.source.id)
        assertEquals("kuwaiti", flipped.targetKey)
        assertNull(flipped.language)
        assertTrue(flipped.sourceIsDialect.not())
    }

    @Test
    fun autoDetectLandsOnTheScriptOfTheTypedText() {
        val latin = QuickDirection(source = SourceLanguage.AUTO, dialect = Dialect.NAJDI).swapped(textIsArabic = false)
        assertEquals("l:en", latin.targetKey)
        assertEquals("English", latin.targetLabel)

        val arabic = QuickDirection(source = SourceLanguage.AUTO, dialect = Dialect.SHARQIYA).swapped(textIsArabic = true)
        assertEquals("l:ar", arabic.targetKey)
    }

    @Test
    fun arabiziLandsOnArabicBecauseItIsArabicInLatinLetters() {
        val flipped = QuickDirection(source = SourceLanguage.ARABIZI).swapped()
        assertEquals("l:ar", flipped.targetKey)
    }

    @Test
    fun pickingAWorldLanguageKeepsTheDialectForTheNextFlip() {
        val picked = QuickDirection(source = SourceLanguage.of(english), dialect = Dialect.BAHRAINI)
            .toward(Languages.fromId("de")!!)

        assertEquals("l:de", picked.targetKey)
        assertEquals("German", picked.targetLabel)
        assertEquals(Dialect.BAHRAINI, picked.swapped().dialect)
    }

    @Test
    fun pickingADialectClearsAWorldLanguageTarget() {
        val picked = QuickDirection(source = SourceLanguage.of(english), language = english)
            .toward(Dialect.OMANI)

        assertEquals("omani", picked.targetKey)
        assertNull(picked.language)
        assertEquals("🇴🇲", picked.targetFlag)
    }

    @Test
    fun everyDialectAndLanguageIsAPickableTarget() {
        Dialect.entries.forEach { dialect ->
            assertEquals(dialect.id, QuickDirection(dialect = dialect).targetKey)
        }
        Languages.all.forEach { language ->
            assertEquals(language.key, QuickDirection(language = language).targetKey)
        }
        assertTrue(Languages.all.size > 100)
    }
}
