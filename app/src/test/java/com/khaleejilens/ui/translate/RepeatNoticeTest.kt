package com.khaleejilens.ui.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepeatNoticeTest {

    @Test
    fun sameWordingAgainNamesTheFreshRun() {
        assertEquals(
            "Translated again in 1.4s",
            repeatNotice("ها يا خوي، شو العلوم؟", "ها يا خوي، شو العلوم؟", elapsedMs = 1_380),
        )
    }

    @Test
    fun fastRunStillRoundsToOneDecimal() {
        assertEquals("Translated again in 0.6s", repeatNotice("مرحبا", "مرحبا", elapsedMs = 642))
    }

    @Test
    fun changedWordingNeedsNoNotice() {
        assertNull(repeatNotice("مرحبا", "هلا", elapsedMs = 900))
    }

    @Test
    fun firstRunHasNothingToCompare() {
        assertNull(repeatNotice(null, "مرحبا", elapsedMs = 900))
    }
}
