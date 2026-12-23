package com.flowfolio.feature.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every Settings page can be reached from the hub and found by its rows. */
class SettingsSectionsTest {
    @Test
    fun `each page is in exactly one group`() {
        val listed = SettingsSection.entries.flatMap { it.pages }
        assertEquals(SettingsPage.entries.sorted(), listed.sorted())
    }

    @Test
    fun `each page but AI, which has a screen of its own, has rows to search`() {
        (SettingsPage.entries - SettingsPage.Ai).forEach {
            assertTrue(it.name, SettingsIndex[it].orEmpty().isNotEmpty())
        }
    }
}
