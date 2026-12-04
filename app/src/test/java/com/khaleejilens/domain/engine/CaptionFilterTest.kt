package com.khaleejilens.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    // A transcript of a YouTube page that read "2.2M views • 4 months ago" three times while the
    // video's own caption sat unread above it. The page's metadata is not speech, and the band has
    // to follow the video instead of the bottom of the screen.
    @Test
    fun aViewCountUnderAPortraitVideoIsNotASubtitle() {
        listOf(
            "2.2M views • 4 months ago",
            "2.2 million views • 4 months ago",
            "2.2gl M views 4 months ago",
            "853K views • 3 weeks ago",
            "4 months ago",
            "3 weeks ago",
            "1.2M subscribers",
            "No views",
            "2.2K watching now",
            "مسلسل شباب البومب | الضائع الحلقة الكاملة",
        ).forEach { assertFalse(it, CaptionFilter.isSpeechLike(it)) }
        assertTrue(
            "the caption the player showed",
            CaptionFilter.isSpeechLike("ايه ما شاء الله العمر كله"),
        )
    }

    @Test
    fun speakingAboutViewsOrTimeKeepsTheLine() {
        assertTrue(CaptionFilter.isSpeechLike("I have different views on that"))
        assertTrue(CaptionFilter.isSpeechLike("He saw it three months ago"))
    }

    @Test
    fun movingRowsFindThePlayingVideoAndSkipTheCard() {
        val width = 8
        val height = 12
        val previous = ByteArray(width * height) { 20 }
        val current = previous.copyOf()
        for (row in 1..4) for (col in 0 until width) current[row * width + col] = 200.toByte()
        // The transcript card redraws its lines under the video; those rows are not the video.
        for (row in 8..10) for (col in 0 until width) current[row * width + col] = 200.toByte()
        assertEquals(1..4, CaptionFilter.movingRows(previous, current, width, height, ignoreBelowRow = 8))
    }

    @Test
    fun aPausedVideoHasNoMovingRows() {
        val grid = ByteArray(64) { 30 }
        assertNull(CaptionFilter.movingRows(grid, grid.copyOf(), 8, 8))
    }

    @Test
    fun theSubtitleBandFollowsTheVideoOnAPortraitPage() {
        // 1080x2460 YouTube page: the video is the top third, its caption sits near the video's
        // bottom edge (y~760), and the description's view count sits below at y~1250.
        val band = CaptionFilter.videoSubtitleBand(
            moving = 0..21,
            gridHeight = 64,
            frameHeight = 2460,
            cardTop = 1900,
            cardBottom = 2340,
        )
        assertNotNull(band)
        assertTrue("caption line is inside the band: $band", 760 in band!!)
        assertTrue("view count is outside the band: $band", 1250 !in band)
        assertTrue("band stays on the video: $band", band.last <= 846)
    }

    @Test
    fun theSubtitleBandReadsAboveACardParkedOverTheVideo() {
        val band = CaptionFilter.videoSubtitleBand(0..21, 64, 2460, cardTop = 700, cardBottom = 1500)!!
        assertTrue("stops at the card: $band", band.last <= 700)
        assertTrue(band.last > band.first)
    }

    @Test
    fun theMovingWindowIsTheUnionOfTheRecentPolls() {
        assertEquals(0..40, CaptionFilter.span(listOf(10..20, 0..5, 30..40)))
        assertNull(CaptionFilter.span(emptyList()))
    }

    @Test
    fun theSubtitleBandGivesUpWhenTheCardCoversItOrNothingMoved() {
        assertNull(CaptionFilter.videoSubtitleBand(0..21, 64, 2460, cardTop = 600, cardBottom = 1200))
        assertNull(CaptionFilter.videoSubtitleBand(null, 64, 2460, cardTop = 0, cardBottom = 0))
    }
}
