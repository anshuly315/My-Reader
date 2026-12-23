package com.flowfolio.core.datastore

import com.flowfolio.core.model.AppStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/** The one-time move from Material You to the Paper look. */
class PaperLookTest {
    @Test
    fun `Material You from before the Paper look opens as Paper`() {
        assertEquals(AppStyle.FLOWFOLIO, AppStyle.MATERIAL.orPaper(chosen = false))
    }

    @Test
    fun `a theme picked since then is kept`() {
        AppStyle.entries.forEach { assertEquals(it, it.orPaper(chosen = true)) }
    }

    @Test
    fun `other themes never move`() {
        assertEquals(AppStyle.RUSTIC, AppStyle.RUSTIC.orPaper(chosen = false))
        assertEquals(AppStyle.AMOLED, AppStyle.AMOLED.orPaper(chosen = false))
    }
}
