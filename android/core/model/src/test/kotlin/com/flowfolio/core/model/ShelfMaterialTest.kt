package com.flowfolio.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Two looks the reader chooses: what the shelves are made of, and how the page slider is drawn. */
class ShelfMaterialTest {
    @Test
    fun shelvesAreTheCabinetUntilAnotherIsChosen() {
        assertEquals(ShelfMaterial.CABINET, Options.shelfMaterial(emptyMap()))
        assertEquals(ShelfMaterial.AUTO, Options.shelfMaterial(mapOf(Options.SHELF_MATERIAL to "AUTO")))
        assertEquals(ShelfMaterial.MARBLE, Options.shelfMaterial(mapOf(Options.SHELF_MATERIAL to "MARBLE")))
    }

    @Test
    fun aMaterialThisVersionDoesNotKnowIsTheCabinet() {
        assertEquals(ShelfMaterial.CABINET, Options.shelfMaterial(mapOf(Options.SHELF_MATERIAL to "VELVET")))
    }

    @Test
    fun thePageSliderIsASlimLineUnlessThePageEdgesAreChosen() {
        assertFalse(Options.pageEdges(emptyMap()))
        assertFalse(Options.pageEdges(mapOf(Options.PAGE_SLIDER to "line")))
        assertTrue(Options.pageEdges(mapOf(Options.PAGE_SLIDER to "edges")))
    }
}
