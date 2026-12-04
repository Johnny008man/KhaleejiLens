package com.khaleejilens.data.provider

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderShortNameTest {
    @Test
    fun everyCompanyHasAOneLineName() {
        ProviderKind.entries.forEach { kind ->
            assertTrue("${kind.id} has a blank short name", kind.shortName.isNotBlank())
            assertFalse(
                "${kind.id} short name still carries the vendor note: ${kind.shortName}",
                kind.shortName.contains("(") || kind.shortName.contains(")"),
            )
        }
    }

    @Test
    fun theNameKeepsTheCompanyAndDropsTheProductNote() {
        assertTrue(ProviderKind.GEMINI.shortName == "Gemini")
        assertTrue(ProviderKind.OPENROUTER.shortName.isNotBlank())
    }
}
