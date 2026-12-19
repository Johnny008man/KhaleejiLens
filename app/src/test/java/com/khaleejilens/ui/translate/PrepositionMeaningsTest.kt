package com.khaleejilens.ui.translate

import org.junit.Assert.assertEquals
import org.junit.Test

class PrepositionMeaningsTest {

    @Test
    fun commonPrepositionsGetAnEnglishMeaning() {
        assertEquals("في = in / about", PrepositionMeanings.withMeaning("في"))
        assertEquals("من = from / than", PrepositionMeanings.withMeaning("من"))
        assertEquals("على = on / upon / must", PrepositionMeanings.withMeaning("على"))
        assertEquals("لـ = for / to / belonging to", PrepositionMeanings.withMeaning("لـ"))
    }

    @Test
    fun attachedFormsAndDiacriticsAreResolved() {
        assertEquals("عليه = on him / he must", PrepositionMeanings.withMeaning("عليه"))
        assertEquals("فِي = in / about", PrepositionMeanings.withMeaning("فِي"))
        assertEquals("معه = with him / with it", PrepositionMeanings.withMeaning(" معه "))
    }

    @Test
    fun anExistingMeaningIsNotDuplicated() {
        assertEquals("في = in", PrepositionMeanings.withMeaning("في = in"))
        assertEquals("في (in)", PrepositionMeanings.withMeaning("في (in)"))
    }

    @Test
    fun unknownOrBlankInputStaysUnchanged() {
        assertEquals("شيء", PrepositionMeanings.withMeaning("شيء"))
        assertEquals("", PrepositionMeanings.withMeaning("   "))
    }
}
