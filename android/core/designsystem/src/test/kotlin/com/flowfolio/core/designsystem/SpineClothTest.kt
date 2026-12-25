package com.flowfolio.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpineClothTest {
    private fun cover(color: Color) = BookColors(color, color, Color.White)

    @Test
    fun aBookIsBoundInItsCoversColour() {
        val green = Color(0xFF2E6B3F)
        assertEquals(green, SpineCloth.of(cover(green), "a").color)
    }

    @Test
    fun aCoverThatIsOnlyPaperGetsOneOfOurCloths() {
        val cloth = SpineCloth.of(cover(Color(0xFFF7F5F2)), "a")
        assertTrue(cloth.color in SpineCloth.CLOTHS)
        assertEquals("the same one every time", cloth, SpineCloth.of(null, "a"))
    }

    @Test
    fun theTitleCanBeReadWhateverTheCoversColour() {
        val steps = (0..255 step 15).toList()
        val covers = steps.flatMap { r -> steps.flatMap { g -> steps.map { b -> Color(r, g, b) } } }
        (covers + SpineCloth.CLOTHS).forEach { color ->
            val cloth = SpineCloth.of(cover(color), "a")
            val shows = contrast(cloth.ink, cloth.color)
            assertTrue("${cloth.color} has a contrast of $shows", shows >= 3f)
        }
    }

    @Test
    fun ourOwnClothsArePressedInGiltButForThePaleOne() {
        assertEquals(1, SpineCloth.CLOTHS.count { SpineCloth.of(cover(it), "a").ink.luminance() < 0.1f })
    }
}
