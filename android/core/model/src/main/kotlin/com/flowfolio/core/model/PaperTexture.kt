@file:Suppress("MagicNumber") // the shape of each paper: thread widths, fibre lengths and their weights

package com.flowfolio.core.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * A paper's surface, drawn faintly over the page. Each is made here from numbers, as a square [tile] that repeats
 * without a seam, so there is no picture to ship and nobody's artwork to credit.
 */
enum class PaperTexture {
    NONE,

    /** Uncoated book paper: a fine, even grain. */
    GRAIN,

    /** Woven cloth: threads across and down. */
    LINEN,

    /** Handmade paper: soft clouds with short fibres lying every way. */
    FIBRE;

    /** The surface as [side] x [side] ARGB pixels: black where it dips, white where it rises, nearly clear. */
    fun tile(side: Int): IntArray {
        val height = when (this) {
            NONE -> FloatArray(side * side)
            GRAIN -> mix(side, smooth(noise(side, 1), side, 1) to 0.7f, smooth(noise(side, 2), side, 5) to 0.3f)
            LINEN -> linen(side)
            FIBRE -> mix(side, smooth(noise(side, 3), side, 9) to 0.45f, fibres(side) to 0.55f)
        }
        val most = height.maxOf { abs(it) }.takeIf { it > 0f } ?: return IntArray(side * side)
        return IntArray(side * side) { i ->
            val v = height[i] / most
            val alpha = (abs(v) * STRONGEST).toInt()
            (alpha shl 24) or (if (v > 0f) 0xFFFFFF else 0)
        }
    }

    private fun linen(side: Int): FloatArray {
        val across = smooth(noise(side, 4), side, 1)
        val threads = side / THREAD
        // Each thread has its own thickness, so the weave does not look ruled.
        val random = Random(5)
        val warp = FloatArray(threads) { 0.6f + random.nextFloat() * 0.8f }
        val weft = FloatArray(threads) { 0.6f + random.nextFloat() * 0.8f }
        return FloatArray(side * side) { i ->
            val x = i % side
            val y = i / side
            val down = sin(2 * PI * x / THREAD).toFloat() * warp[(x / THREAD) % threads]
            val over = sin(2 * PI * y / THREAD).toFloat() * weft[(y / THREAD) % threads]
            // Threads pass over and under each other by turns.
            val top = if ((x / THREAD + y / THREAD) % 2 == 0) down * 0.7f + over * 0.3f else down * 0.3f + over * 0.7f
            top * 0.55f + across[i] * 0.45f
        }
    }

    private fun fibres(side: Int): FloatArray {
        val out = FloatArray(side * side)
        val random = Random(6)
        repeat(side * side / 420) {
            var x = random.nextFloat() * side
            var y = random.nextFloat() * side
            var way = random.nextFloat() * 2f * PI.toFloat()
            val bend = (random.nextFloat() - 0.5f) * 0.12f
            val weight = if (random.nextFloat() < 0.6f) -1f else 0.8f
            repeat(12 + random.nextInt(26)) {
                val at = y.toInt().mod(side) * side + x.toInt().mod(side)
                out[at] = weight
                x += cos(way)
                y += sin(way)
                way += bend
            }
        }
        return smooth(out, side, 1)
    }

    private companion object {
        /** The strongest a texture gets, out of 255: seen, but never in the way of the text. */
        const val STRONGEST = 34

        /** A thread's width in pixels; tiles are a multiple of it, twice, so the weave repeats. */
        const val THREAD = 4

        fun noise(side: Int, seed: Int): FloatArray {
            val random = Random(seed)
            return FloatArray(side * side) { random.nextFloat() * 2f - 1f }
        }

        /** A box blur of [reach] pixels each way, across then down, wrapping at the edges; then set to -1..1. */
        fun smooth(from: FloatArray, side: Int, reach: Int): FloatArray {
            val across = FloatArray(from.size) { i ->
                val row = i / side * side
                var sum = 0f
                for (d in -reach..reach) sum += from[row + (i % side + d).mod(side)]
                sum
            }
            val both = FloatArray(from.size) { i ->
                var sum = 0f
                for (d in -reach..reach) sum += across[(i / side + d).mod(side) * side + i % side]
                sum
            }
            val most = both.fold(0f) { m, v -> max(m, abs(v)) }
            return if (most == 0f) both else FloatArray(both.size) { both[it] / most }
        }

        fun mix(side: Int, a: Pair<FloatArray, Float>, b: Pair<FloatArray, Float>) =
            FloatArray(side * side) { a.first[it] * a.second + b.first[it] * b.second }
    }
}
