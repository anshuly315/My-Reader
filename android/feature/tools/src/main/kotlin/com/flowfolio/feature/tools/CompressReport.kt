@file:Suppress("MagicNumber")

package com.flowfolio.feature.tools

import com.flowfolio.core.pdftools.PictureSettings
import com.flowfolio.core.pdftools.SizeResult
import java.util.Locale
import kotlin.math.roundToInt

/** How Compress decides how small to go. */
enum class CompressMode { TARGET, LIGHT, BALANCED, STRONG, CUSTOM }

/** The picture settings [options] ask for; null when a target size decides instead or a number can't be read. */
internal fun pictureSettings(options: ToolOptions): PictureSettings? = when (options.compress) {
    CompressMode.TARGET -> null

    CompressMode.LIGHT -> PictureSettings.LIGHT

    CompressMode.BALANCED -> PictureSettings.BALANCED

    CompressMode.STRONG -> PictureSettings.STRONG

    CompressMode.CUSTOM -> {
        val dpi = options.pictureDpi.trim().toIntOrNull()?.takeIf { it in 36..600 }
        val quality = options.pictureQuality.trim().toIntOrNull()?.takeIf { it in 1..100 }
        if (dpi != null && quality != null) PictureSettings(dpi, quality) else null
    }
}

/** What Compress did to one file. [after] is null when it could not be made smaller, so there is nothing to save. */
internal data class Compressed(
    val name: String,
    val before: Long,
    val after: Long?,
    val targetBytes: Long? = null,
    val size: SizeResult? = null,
    val error: String? = null
)

/** What to tell the reader about a run: a full sentence for one file, a total and the exceptions for several. */
internal fun compressReport(files: List<Compressed>): String {
    files.singleOrNull()?.let { return about(it) }
    val made = files.filter { it.after != null }
    val lines = mutableListOf<String>()
    if (made.isNotEmpty()) {
        val before = made.sumOf { it.before }
        val after = made.sumOf { it.after ?: 0L }
        lines += "Made ${made.size} of ${files.size} PDFs smaller: ${megabytes(after)} in all, from " +
            "${megabytes(before)} (${saved(before, after)})."
    }
    files.filter { it.after == null || it.size?.reached == false || it.size?.flattened == true }
        .forEach { lines += "${it.name}: ${about(it)}" }
    return lines.joinToString("\n")
}

private fun about(f: Compressed): String {
    val after = f.after
    val pictures = "Pages were turned into pictures, so text can't be selected."
    return when {
        f.error != null -> f.error

        f.targetBytes != null && f.before <= f.targetBytes ->
            "Already ${megabytes(f.before)}, under the target. Nothing was changed."

        after == null -> "Could not be made smaller than its ${megabytes(f.before)} this way. Nothing was changed." +
            if (f.size?.triedPictures == false) " $PICTURES_HINT" else ""

        f.size?.reached == false -> "Could not reach the target. The smallest it gets is ${megabytes(after)}, from " +
            "${megabytes(f.before)}. " + if (f.size.triedPictures) {
                if (f.size.flattened) pictures else ""
            } else {
                PICTURES_HINT
            }

        else -> "Made ${megabytes(after)} from ${megabytes(f.before)} (${saved(f.before, after)})." +
            if (f.size?.flattened == true) " $pictures" else ""
    }.trim()
}

private const val PICTURES_HINT =
    "Choose “Pictures if needed” to go smaller (text then can't be selected)."

/** How much smaller, never rounded up to a claim that nothing is left or down to no change. */
internal fun saved(before: Long, after: Long): String {
    val percent = ((before - after) * 100.0 / before).roundToInt().coerceIn(0, 99)
    return if (percent == 0) "under 1% smaller" else "$percent% smaller"
}

private fun megabytes(bytes: Long) = String.format(Locale.US, "%.2f MB", bytes / 1048576.0)
