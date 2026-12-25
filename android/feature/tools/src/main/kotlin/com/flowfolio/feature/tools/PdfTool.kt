package com.flowfolio.feature.tools

import androidx.annotation.StringRes
import com.flowfolio.core.designsystem.Glyph

/** What a tool takes in. */
enum class ToolInput { ONE_PDF, MANY_PDF, IMAGES, BOOK, NONE, PDF_AND_IMAGE }

/** What a tool is for: the headings its page groups the tools under. */
enum class ToolKind(@StringRes val title: Int) {
    PAGES(R.string.tools_kind_pages),
    FILE(R.string.tools_kind_file),
    SHAPE(R.string.tools_kind_shape),
    CHECK(R.string.tools_kind_check)
}

/** The PDF tools, after Stirling-PDF's, that run on the phone. */
enum class PdfTool(
    @StringRes val title: Int,
    @StringRes val sub: Int,
    val glyph: Glyph,
    val input: ToolInput = ToolInput.ONE_PDF
) {
    MERGE(R.string.tool_merge, R.string.tool_merge_sub, Glyph.Merge, ToolInput.MANY_PDF),
    SPLIT(R.string.tool_split, R.string.tool_split_sub, Glyph.Fork),
    EXTRACT(R.string.tool_extract, R.string.tool_extract_sub, Glyph.PageOut),
    REMOVE(R.string.tool_remove, R.string.tool_remove_sub, Glyph.PageMinus),
    ROTATE(R.string.tool_rotate, R.string.tool_rotate_sub, Glyph.PageTurned),
    REORDER(R.string.tool_reorder, R.string.tool_reorder_sub, Glyph.Reorder),
    COMPRESS(R.string.tool_compress, R.string.tool_compress_sub, Glyph.Squeeze, ToolInput.MANY_PDF),
    PROTECT(R.string.tool_protect, R.string.tool_protect_sub, Glyph.Lock),
    UNLOCK(R.string.tool_unlock, R.string.tool_unlock_sub, Glyph.Unlock),
    METADATA(R.string.tool_metadata, R.string.tool_metadata_sub, Glyph.Tag),
    CROP(R.string.tool_crop, R.string.tool_crop_sub, Glyph.Crop),
    FLATTEN(R.string.tool_flatten, R.string.tool_flatten_sub, Glyph.Layers),
    PDF_TO_IMAGES(R.string.tool_pdf_to_images, R.string.tool_pdf_to_images_sub, Glyph.Picture),
    BLANK_PAGES(R.string.tool_blank, R.string.tool_blank_sub, Glyph.PageBlank),
    N_UP(R.string.tool_nup, R.string.tool_nup_sub, Glyph.Grid),
    SCALE_A4(R.string.tool_scale_a4, R.string.tool_scale_a4_sub, Glyph.FitPage),
    BOOKLET(R.string.tool_booklet, R.string.tool_booklet_sub, Glyph.Booklet),
    SPLIT_BOOKMARKS(R.string.tool_split_bookmarks, R.string.tool_split_bookmarks_sub, Glyph.CutLine),
    REMOVE_ANNOTATIONS(R.string.tool_remove_annotations, R.string.tool_remove_annotations_sub, Glyph.Eraser),
    COMPARE(R.string.tool_compare, R.string.tool_compare_sub, Glyph.Compare, ToolInput.MANY_PDF);

    /** The heading it is found under. */
    val kind: ToolKind
        get() = when (this) {
            MERGE, SPLIT, EXTRACT, REMOVE, ROTATE, REORDER, BLANK_PAGES, SPLIT_BOOKMARKS -> ToolKind.PAGES
            COMPRESS, PROTECT, UNLOCK, METADATA, FLATTEN, REMOVE_ANNOTATIONS -> ToolKind.FILE
            CROP, SCALE_A4, N_UP, BOOKLET -> ToolKind.SHAPE
            PDF_TO_IMAGES, COMPARE -> ToolKind.CHECK
        }

    /** Whether the order of the chosen files changes the result. */
    val usesOrder: Boolean get() = this == MERGE || this == COMPARE

    /** Whether the tool lets the reader choose pages. */
    val usesPages: Boolean get() = this in setOf(EXTRACT, REMOVE, ROTATE, REORDER, PDF_TO_IMAGES)
}

/** Everything a tool can be asked, kept as the text the reader typed and read when the tool runs. */
data class ToolOptions(
    val pages: String = "",
    val every: String = "1",
    val degrees: Int = 90,
    val text: String = "CONFIDENTIAL",
    val opacity: Float = 0.25f,
    val size: String = "60",
    val start: String = "1",
    val quality: Float = 0.6f,
    val maxWidth: String = "1600",
    val password: String = "",
    val owner: String = "",
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val margin: String = "20",
    val dpi: String = "150",
    val jpeg: Boolean = false,
    val perSheet: Int = 4,
    val compress: CompressMode = CompressMode.TARGET,
    val targetMb: String = "5",
    /** Compress, custom: the sharpness pictures keep (dots per inch as drawn) and their JPEG quality (percent). */
    val pictureDpi: String = "150",
    val pictureQuality: String = "70",
    /** Compress: never redraw pages as pictures, so text stays searchable and selectable. */
    val keepText: Boolean = true
) {
    /**
     * The choices worth keeping for next time, as `key=value` lines. Page lists, passwords and metadata are left out:
     * they belong to one file, and a password should never be stored.
     */
    fun encode(): String = listOf(
        "every" to every,
        "degrees" to degrees,
        "text" to text,
        "opacity" to opacity,
        "size" to size,
        "start" to start,
        "quality" to quality,
        "maxWidth" to maxWidth,
        "margin" to margin,
        "dpi" to dpi,
        "jpeg" to jpeg,
        "perSheet" to perSheet,
        "compress" to compress.name,
        "targetMb" to targetMb,
        "pictureDpi" to pictureDpi,
        "pictureQuality" to pictureQuality,
        "keepText" to keepText
    ).joinToString("\n") { (k, v) -> "$k=${v.toString().replace("\n", " ")}" }

    companion object {
        /** Reads [encode]'s lines back; anything missing or unreadable keeps its usual value. */
        @Suppress("CyclomaticComplexMethod")
        fun decode(text: String?): ToolOptions {
            if (text.isNullOrBlank()) return ToolOptions()
            val m = text.lines().mapNotNull { line -> line.split('=', limit = 2).takeIf { it.size == 2 } }
                .associate { it[0] to it[1] }
            val d = ToolOptions()
            return d.copy(
                every = m["every"] ?: d.every,
                degrees = m["degrees"]?.toIntOrNull() ?: d.degrees,
                text = m["text"] ?: d.text,
                opacity = m["opacity"]?.toFloatOrNull() ?: d.opacity,
                size = m["size"] ?: d.size,
                start = m["start"] ?: d.start,
                quality = m["quality"]?.toFloatOrNull() ?: d.quality,
                maxWidth = m["maxWidth"] ?: d.maxWidth,
                margin = m["margin"] ?: d.margin,
                dpi = m["dpi"] ?: d.dpi,
                jpeg = m["jpeg"]?.toBooleanStrictOrNull() ?: d.jpeg,
                perSheet = m["perSheet"]?.toIntOrNull() ?: d.perSheet,
                compress = CompressMode.entries.firstOrNull { it.name == m["compress"] } ?: d.compress,
                targetMb = m["targetMb"] ?: d.targetMb,
                pictureDpi = m["pictureDpi"] ?: d.pictureDpi,
                pictureQuality = m["pictureQuality"] ?: d.pictureQuality,
                keepText = m["keepText"]?.toBooleanStrictOrNull() ?: d.keepText
            )
        }
    }
}
