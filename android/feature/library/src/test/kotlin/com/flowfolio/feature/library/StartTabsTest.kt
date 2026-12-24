package com.flowfolio.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test

class StartTabsTest {
    /** The names offered and the tabs saved come from one list, so a choice can never save another tab. */
    @Test
    fun theAppCanOpenOnEveryTabButSettings() = assertEquals(
        listOf(
            "home" to R.string.custom_tab_home,
            "library" to R.string.custom_tab_library,
            "explore" to R.string.custom_tab_explore,
            "listen" to R.string.custom_tab_listen,
            "notebook" to R.string.custom_tab_notebook,
            "tools" to R.string.custom_tab_tools
        ),
        START_TABS
    )
}
