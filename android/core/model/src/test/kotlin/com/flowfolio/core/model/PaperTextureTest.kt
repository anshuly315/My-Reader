package com.flowfolio.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperTextureTest {
    @Test
    fun `no texture is clear`() {
        assertTrue(PaperTexture.NONE.tile(SIDE).all { it == 0 })
    }

    @Test
    fun `every texture is faint, seen, and the same each time`() {
        for (texture in PaperTexture.entries - PaperTexture.NONE) {
            val tile = texture.tile(SIDE)
            val alphas = tile.map { it ushr 24 }
            assertTrue("$texture", alphas.max() in 20..40)
            assertTrue(
                "$texture darkens and lightens",
                tile.any { it and 0xFFFFFF == 0 } && tile.any { it and 0xFF > 0 }
            )
            // As much up as down, or the page would change colour under it.
            val lean = tile.sumOf { (it ushr 24) * (if (it and 0xFF > 0) 1 else -1) } / tile.size.toDouble()
            assertTrue("$texture leans $lean", lean in -4.0..4.0)
            assertArrayEquals(tile, texture.tile(SIDE))
        }
    }

    private companion object {
        const val SIDE = 128
    }
}
