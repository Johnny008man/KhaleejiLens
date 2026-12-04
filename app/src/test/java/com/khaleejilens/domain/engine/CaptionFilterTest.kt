package com.khaleejilens.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screenshot that reported this bug showed a transcript of an ad card: "base44.com",
 * "Start now", "Swipe to view site", plus "DDR5" and "RAM" from a hardware video. None of those
 * are captions, so none of them may reach the transcript.
 */
class CaptionFilterTest {

    @Test
    fun adCardTextIsNotASubtitle() {
        listOf("base44.com", "Start now", "Swipe to view site", "Skip", "Visit advertiser").forEach {
            assertFalse(it, CaptionFilter.isSpeechLike(it))
        }
    }

    @Test
    fun hardwareLabelsAreNotASubtitle() {
        listOf("DDR5", "RAM", "16GB DDR5 RAM", "RTX 4090", "8 GB", "12:58", "100K views", "$49.99")
            .forEach { assertFalse(it, CaptionFilter.isSpeechLike(it)) }
    }

    @Test
    fun playerChromeInCapitalsIsNotASubtitle() {
        assertFalse("SKIP AD", CaptionFilter.isSpeechLike("SKIP AD"))
        assertFalse("AUTOPLAY", CaptionFilter.isSpeechLike("AUTOPLAY"))
    }

    @Test
    fun speechIsKept() {
        listOf(
            "Where are you going?",
            "I will see you tomorrow, inshallah.",
            "Hello.",
            "Subhana Allah, look at this view.",
            "This phone has 16GB of RAM and it still lags.",
        ).forEach { assertTrue(it, CaptionFilter.isSpeechLike(it)) }
    }

    @Test
    fun readingBandLeavesOutTheAdCardAndTheNavigationBar() {
        val band = CaptionFilter.readingBand(frameHeight = 2460, cardBottom = 0, wholeScreen = false)
        // The ad card text of the screenshot (base44.com, Bring your ideas to life, Start now)
        // sits between y=250 and y=1400; a caption line sits around y=1750.
        assertTrue("band starts above the ad card: $band", band.first > 1400)
        assertTrue("caption line is inside the band: $band", 1750 in band)
        assertTrue("navigation bar is outside the band: $band", band.last < 2400)
    }

    @Test
    fun readingBandKeepsEverythingBelowTheCardForTheWholeScreenMode() {
        val band = CaptionFilter.readingBand(frameHeight = 2460, cardBottom = 1200, wholeScreen = true)
        assertEquals(1200, band.first)
        assertEquals(2460, band.last)
    }

    @Test
    fun `arabic captions survive the uppercase and single word rules`() {
        listOf(
            "أريد أن أذهب إلى السوق الآن.",
            "أهلا وسهلا",
            "نعم",
            "شنو تسوي الحين؟",
        ).forEach { assertTrue(it, CaptionFilter.isSpeechLike(it)) }
    }

    @Test
    fun selectKeepsWideCentredCaptionLinesOnly() {
        val spans = listOf(
            CaptionSpan("I know", 900, 940, 520, 560),
            CaptionSpan("Where are you going?", 960, 1010, 240, 840),
        )
        val picked = CaptionFilter.select(spans, frameWidth = 1080, frameHeight = 1920, wholeScreen = false)
        assertEquals(listOf("Where are you going?"), picked)
    }

    @Test
    fun selectDropsTheTopOfTheScreenWhenReadingEverything() {
        val spans = listOf(
            CaptionSpan("Where are you going?", 240, 300, 240, 840),
            CaptionSpan("I will see you tomorrow.", 1600, 1660, 240, 840),
        )
        val picked = CaptionFilter.select(spans, frameWidth = 1080, frameHeight = 1920, wholeScreen = true)
        assertEquals(listOf("I will see you tomorrow."), picked)
    }

    @Test
    fun selectCapsTheLinesOfOneFrame() {
        val spans = (1..5).map {
            CaptionSpan("Line number $it here", 900 + it * 60, 940 + it * 60, 200, 880)
        }
        val picked = CaptionFilter.select(spans, frameWidth = 1080, frameHeight = 1920, wholeScreen = false)
        assertEquals(3, picked.size)
    }

    @Test
    fun aPunctuatedOneWordLineSurvivesTheNarrowBoxRule() {
        val spans = listOf(CaptionSpan("Run!", 900, 936, 520, 560))
        val picked = CaptionFilter.select(spans, frameWidth = 1080, frameHeight = 1920, wholeScreen = false)
        assertEquals(listOf("Run!"), picked)
    }

    @Test
    fun aSpokenNumberSurvivesWhileAPriceTagDoesNot() {
        assertFalse(CaptionFilter.isSpeechLike("$49.99"))
        assertTrue(CaptionFilter.isSpeechLike("I saved 50% today"))
        assertTrue(CaptionFilter.isSpeechLike("It holds 16 GB and still lags"))
        assertTrue(CaptionFilter.isSpeechLike("Okay"))
    }

    @Test
    fun theBandStartsUnderACardParkedOnTheSubtitles() {
        val open = CaptionFilter.readingBand(frameHeight = 1920, cardBottom = 0, wholeScreen = false)
        assertEquals(1228, open.first)
        val covered = CaptionFilter.readingBand(frameHeight = 1920, cardBottom = 1500, wholeScreen = false)
        assertEquals(1500, covered.first)
        assertTrue(covered.last > covered.first)
    }
}
