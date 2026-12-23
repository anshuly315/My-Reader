package com.flowfolio.core.designsystem

import android.content.Context
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.model.MaterialSeed
import com.flowfolio.core.model.SchemeStyle
import com.flowfolio.core.model.SchemeTuning
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Material You's small text reads at 4.5:1 for every colour, style and contrast, and for the wallpaper's colours. */
@RunWith(AndroidJUnit4::class)
class MaterialInkTest {
    @Test
    fun `small text is readable in every Material You scheme`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val pale = mutableListOf<String>()
        for (seed in MaterialSeed.entries) {
            for (style in SchemeStyle.entries) {
                for (contrast in 0..2) {
                    val family = materialFamily(context, seed, SchemeTuning(style, contrast))
                    for (p in listOf(family.light, family.dark)) {
                        val worst = listOf(p.bg, p.bg2, p.surface, p.surface2).minOf { fill ->
                            val a = p.ink3.luminance()
                            val b = fill.luminance()
                            (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
                        }
                        if (worst < 4.5f) pale += "$seed $style $contrast dark=${p.dark}: $worst"
                    }
                }
            }
        }
        assertTrue(pale.joinToString("\n"), pale.isEmpty())
    }
}
