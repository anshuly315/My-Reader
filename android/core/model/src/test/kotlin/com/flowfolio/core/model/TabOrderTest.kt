package com.flowfolio.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** An order the reader saved before a tab existed gets that tab where it belongs, once. */
class TabOrderTest {
    private fun order(saved: String) = Options.tabOrder(mapOf(Options.TAB_ORDER to saved)).joinToString(",")

    @Test
    fun noSavedOrderStaysEmpty() = assertEquals("", order(""))

    @Test
    fun anOldOrderGainsHomeExploreAndListen() =
        assertEquals("home,library,explore,listen,notebook,tools", order("library,notebook,tools"))

    @Test
    fun anOrderWithExploreGainsListenAfterIt() =
        assertEquals("explore,listen,home,library", order("explore,home,library"))

    @Test
    fun aFullOrderIsLeftAlone() = assertEquals("listen,home,library,explore", order("listen,home,library,explore"))
}
