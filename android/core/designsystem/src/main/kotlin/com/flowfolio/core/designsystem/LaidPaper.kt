package com.flowfolio.core.designsystem

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** The Paper look's background: soft, uneven cotton paper, drawn once into a tile whose edges meet. */
internal fun Modifier.laidPaper(dark: Boolean): Modifier = drawWithCache {
    val brush = ShaderBrush(ImageShader(if (dark) darkSheet else lightSheet, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind { drawRect(brush) }
}

private val lightSheet: ImageBitmap by lazy { sheet(LIGHT_STRENGTH) }
private val darkSheet: ImageBitmap by lazy { sheet(DARK_STRENGTH) }

/**
 * The sheet as seen with light from the top left: a height map of three sizes of bump, shaded by its slope. Slopes
 * facing the light are a touch of white and those facing away a touch of brown, so it tints any background.
 */
private fun sheet(strength: Float): ImageBitmap {
    val n = SHEET
    val random = Random(SEED)
    val height = FloatArray(n * n)
    for ((cells, weight) in BUMPS) {
        val grid = FloatArray(cells * cells) { random.nextFloat() }
        for (y in 0 until n) {
            for (x in 0 until n) height[y * n + x] += weight * wrapped(grid, cells, x, y)
        }
    }
    val pixels = IntArray(n * n) { i ->
        val x = i % n
        val y = i / n
        val slope = height[i] - height[(y + 1) % n * n + (x + 1) % n]
        val alpha = (abs(slope) * strength * OPAQUE).roundToInt().coerceIn(0, MAX_ALPHA)
        (alpha shl ALPHA_SHIFT) or if (slope > 0) SHADE else LIGHT
    }
    return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** [grid] read between its points, wrapping at the edges so the tiles join without a seam. */
private fun wrapped(grid: FloatArray, cells: Int, x: Int, y: Int): Float {
    val gx = x.toFloat() * cells / SHEET
    val gy = y.toFloat() * cells / SHEET
    val x0 = gx.toInt()
    val y0 = gy.toInt()
    val fx = smooth(gx - x0)
    val fy = smooth(gy - y0)
    fun at(cx: Int, cy: Int) = grid[cy % cells * cells + cx % cells]
    val top = at(x0, y0) * (1 - fx) + at(x0 + 1, y0) * fx
    val bottom = at(x0, y0 + 1) * (1 - fx) + at(x0 + 1, y0 + 1) * fx
    return top * (1 - fy) + bottom * fy
}

@Suppress("MagicNumber") // the usual 3t² - 2t³ ease
private fun smooth(t: Float) = t * t * (3 - 2 * t)

/** How many bumps cross the tile, and how high each size stands. */
private val BUMPS = listOf(20 to 1f, 56 to 0.5f, 128 to 0.16f)
private const val SHEET = 512
private const val SEED = 1223
private const val LIGHT_STRENGTH = 0.36f
private const val DARK_STRENGTH = 0.2f
private const val OPAQUE = 255
private const val MAX_ALPHA = 60
private const val ALPHA_SHIFT = 24
private const val SHADE = 0x5A4326
private const val LIGHT = 0xFFFFFF
