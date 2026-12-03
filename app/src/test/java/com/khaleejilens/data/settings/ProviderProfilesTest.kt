package com.khaleejilens.data.settings

import com.khaleejilens.data.provider.ProviderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderProfilesTest {

    @Test
    fun everyCompanyGetsItsOwnKeySlot() {
        val slots = ProviderKind.entries.map(ProviderProfiles::keyName)
        assertEquals(ProviderKind.entries.size, slots.toSet().size)
    }

    @Test
    fun modelAndEndpointSlotsAreDistinctPerCompany() {
        ProviderKind.entries.forEach { kind ->
            assertEquals("model_${kind.id}", ProviderProfiles.modelName(kind))
            assertEquals("base_url_${kind.id}", ProviderProfiles.baseUrlName(kind))
            assertNotEquals(ProviderProfiles.modelName(kind), ProviderProfiles.baseUrlName(kind))
        }
    }

    @Test
    fun savedSettingsWinOverTheLegacyGlobalValue() {
        assertEquals("qwen3", ProviderProfiles.inherit("qwen3", "gpt-4o-mini"))
    }

    @Test
    fun aBlankSettingFallsBackToTheLegacyValueOnce() {
        assertEquals("gpt-4o-mini", ProviderProfiles.inherit("", "gpt-4o-mini"))
        assertEquals("gpt-4o-mini", ProviderProfiles.inherit(null, "gpt-4o-mini"))
        assertEquals("", ProviderProfiles.inherit(null, null))
    }

    @Test
    fun theLegacyValueBelongsToTheProviderThatWasSelected() {
        assertEquals(ProviderKind.OPENROUTER, ProviderProfiles.legacyOwner("openrouter"))
        assertEquals(ProviderKind.fromId(null), ProviderProfiles.legacyOwner(null))
    }

    @Test
    fun aCompanySlotNeverCollidesWithALegacyName() {
        ProviderKind.entries.forEach { kind ->
            assertTrue(ProviderProfiles.keyName(kind) != "model")
            assertTrue(ProviderProfiles.keyName(kind) != "base_url")
            assertTrue(ProviderProfiles.keyName(kind) != "provider")
        }
    }
}
