@file:Suppress("MagicNumber", "TooManyFunctions")

package com.flowfolio.core.model

/**
 * How glass bars and sheets look. Each mode differs in several ways at once, so the difference shows even over a
 * plain light screen: [tint] is how much of the surface colour covers what is behind, [blurDp] how much that is
 * smudged, [grain] the frosted noise, [shine] a light sheen down from the top edge and [rim] how bright the edge is.
 *
 * Off is a solid bar; Soft is nearly solid with a gentle blur; Frosted is milky and grainy, with what is behind
 * blurred to colour only; Crystal is clear, so what scrolls behind stays readable, with a bright rim and sheen.
 */
@Suppress("LongParameterList")
enum class GlassMode(
    val blurDp: Int,
    val tint: Float,
    val grain: Float,
    val shine: Float,
    val rim: Float,
    /** Colour boost of what is behind, 1 = none (liquid glass only). */
    val saturation: Float = 1.3f,
    /** Whether the edges bend what is behind like a lens (liquid glass only). */
    val refraction: Boolean = false
) {
    OFF(0, 1f, 0f, 0f, 0.75f, 1f),
    SOFT(10, 0.9f, 0.02f, 0.05f, 0.7f, 1.2f),
    FROSTED(30, 0.62f, 0.14f, 0.1f, 0.85f, 1.3f),
    CRYSTAL(3, 0.22f, 0f, 0.32f, 1f, 1.6f, refraction = true)
}

/**
 * The glass as the reader set it (Settings → Appearance → Glass): a [mode] preset, then its parts, each of which can
 * be moved on its own. [frost] is how much of the surface colour covers what is behind (0..1), [themeTint] how much
 * of the accent colour tints it (0..1), [saturation] the colour boost (1 = none).
 */
data class GlassLook(
    val mode: GlassMode,
    val blurDp: Float,
    val frost: Float,
    val themeTint: Float,
    val saturation: Float,
    val refraction: Boolean,
    val outline: Boolean,
    val grain: Float,
    val shine: Float,
    val rim: Float,
    val customised: Boolean
)

/** The Customise page's choices, read from [UserSettings.options] with a default for anything unset. */
object Options {
    const val GLASS = "glass"
    const val SCHEME_STYLE = "scheme_style"
    const val CONTRAST = "contrast"
    const val CUSTOM_HUE = "custom_hue"
    const val GLASS_GRAIN = "glass_grain"
    const val GLASS_SHINE = "glass_shine"
    const val GLASS_RIM = "glass_rim"
    const val GLASS_READABLE = "glass_readable"
    const val GLASS_FINE = "glass_fine"
    const val GLASS_TAB_BAR = "glass_tab_bar"
    const val GLASS_PANELS = "glass_panels"
    const val SLIDING_TABS = "sliding_tabs"
    const val TAB_LABELS = "tab_labels"
    const val TAB_HEIGHT = "tab_height"
    const val PRESS_FEEL = "press_feel"
    const val SECTION_COLOURS = "section_colours"
    const val GLASS_BLUR = "glass_blur"
    const val GLASS_FROST = "glass_frost"
    const val GLASS_TINT = "glass_tint"
    const val GLASS_SATURATION = "glass_saturation"
    const val GLASS_REFRACTION = "glass_refraction"
    const val GLASS_OUTLINE = "glass_outline"
    const val READER_GLASS = "reader_glass"

    /** The glass sliders and switches: cleared together by Reset, so the preset alone decides again. */
    val glassCustom = listOf(
        GLASS_BLUR,
        GLASS_FROST,
        GLASS_TINT,
        GLASS_SATURATION,
        GLASS_REFRACTION,
        GLASS_OUTLINE,
        GLASS_GRAIN,
        GLASS_SHINE,
        GLASS_RIM
    )
    const val COVER_RADIUS = "cover_radius"
    const val COVER_SIZE = "cover_size"

    /** The size of the books on a shelf's own page, and of the cards in the list of shelves; read by [sizeIndex]. */
    const val SHELF_PAGE_SIZE = "shelf_page_size"
    const val SHELVES_SIZE = "shelves_size"
    const val HIDDEN_TABS = "hidden_tabs"
    const val HIDDEN_TOOLS = "hidden_tools"
    const val ORIENTATION = "orientation"
    const val BLUE_LIGHT = "blue_light"
    const val WARMTH = "warmth"
    const val PAPER_TEXTURE = "paper_texture"
    const val E_INK = "e_ink"
    const val COLUMNS = "columns"
    const val VOLUME_KEYS = "volume_keys"
    const val TAP_ZONE = "tap_zone"
    const val SYNC_FOLDER = "sync_folder"
    const val SYNC_LAST = "sync_last"
    const val SYNC_ON_OPEN = "sync_on_open"
    const val TOOL_ORDER = "tool_order"
    const val TOOL_VIEW = "tool_view"
    const val WIDGET_THEME = "widget_theme"
    const val WIDGET_OPACITY = "widget_opacity"
    const val TAP_LEFT = "tap_left"
    const val TAP_CENTRE = "tap_centre"
    const val TAP_RIGHT = "tap_right"
    const val START_TAB = "start_tab"
    const val OPEN_LAST = "open_last"

    /** The row of free books in Explore, picked by what is in the library. */
    const val RECOMMENDED = "recommended"

    /** Home's parts: the ones put away, the ones folded to their heading, their order, and which books are shown. */
    const val HOME_HIDDEN = "home_hidden"
    const val HOME_FOLDED = "home_folded"
    const val HOME_ORDER = "home_order"
    const val HOME_BOOKS = "home_books"
    const val TAB_ORDER = "tab_order"
    const val DAY_PAPER = "day_paper"
    const val NIGHT_PAPER = "night_paper"
    const val BOOKMARK_DESIGN = "bookmark_design"
    const val PAGE_SLIDER = "page_slider"
    const val SHELF_MATERIAL = "shelf_material"

    /** Whether the bookcase's books stand on their side, their spines showing, rather than facing out. */
    const val SHELF_SPINES = "shelf_spines"

    /** Paper for Auto in a light app, then in a dark one (names of [PaperStyle]); a dark app starts on Black. */
    val dayPapers = listOf("AUTO", "PAPER", "SEPIA")
    val nightPapers = listOf("BLACK", "NIGHT", "RUSTIC")

    fun dayPaperIndex(o: Map<String, String>) = dayPapers.indexOf(o[DAY_PAPER]).coerceAtLeast(0)

    fun nightPaperIndex(o: Map<String, String>) = nightPapers.indexOf(o[NIGHT_PAPER]).coerceAtLeast(0)

    /** Tool names in the order the reader arranged them; tools it does not mention follow in their usual order. */
    fun toolOrder(o: Map<String, String>): List<String> =
        o[TOOL_ORDER]?.split(',')?.filter { it.isNotBlank() }.orEmpty()

    /** How the Tools tab lays tools out: 0 icons, 1 compact (usual), 2 list, 3 large. */
    fun toolView(o: Map<String, String>) = (o[TOOL_VIEW]?.toIntOrNull() ?: 1).coerceIn(0, 3)

    /** Widgets' colours: 0 follow the app, 1 always light, 2 always dark. */
    fun widgetTheme(o: Map<String, String>) = (o[WIDGET_THEME]?.toIntOrNull() ?: 0).coerceIn(0, 2)

    /** Widgets' background, by index into [widgetOpacities]: solid, soft, glassy, clear. */
    val widgetOpacities = listOf(1f, 0.85f, 0.65f, 0.4f)

    fun widgetOpacityIndex(o: Map<String, String>) = (o[WIDGET_OPACITY]?.toIntOrNull() ?: 0).coerceIn(0, 3)

    /** What a tap in one third of the page does: 0 as usual, 1 back, 2 forward, 3 show or hide the bars, 4 nothing. */
    fun tapAction(o: Map<String, String>, key: String): Int {
        // The old "Off" tap zone (before the three thirds) meant no tap turns a page.
        val fallback = if (tapZone(o) == 2 && key != TAP_CENTRE) 4 else 0
        return (o[key]?.toIntOrNull() ?: fallback).coerceIn(0, 4)
    }

    /** The route the app opens on; anything unknown means the library. */
    fun startTab(o: Map<String, String>) = o[START_TAB]?.takeIf { it.isNotBlank() } ?: "home"

    /** Open the book read last, straight into the reader, when the app starts. */
    fun openLast(o: Map<String, String>) = o[OPEN_LAST] == "1"

    /** On unless switched off. */
    fun recommended(o: Map<String, String>) = o[RECOMMENDED] != "0"

    /** Tab routes in the order the reader chose; routes it does not mention keep their usual place after them. */
    fun tabOrder(o: Map<String, String>): List<String> {
        val order = o[TAB_ORDER]?.split(',')?.filter { it.isNotBlank() }.orEmpty()
        // An order chosen before there was a Home tab: Home goes where the Library was, just before it.
        val homed = if (order.isEmpty() || "home" in order) order else order.flatMap(::withHome)
        // Likewise Explore, which came later still: just after the Library. And Listen, just after Explore.
        val explored = if (order.isEmpty() || "explore" in order) homed else homed.flatMap(::withExplore)
        return if (order.isEmpty() || "listen" in order) explored else explored.flatMap(::withListen)
    }

    private fun withListen(tab: String) = if (tab == "explore") listOf(tab, "listen") else listOf(tab)

    private fun withExplore(tab: String) = if (tab == "library") listOf(tab, "explore") else listOf(tab)

    private fun withHome(tab: String) = if (tab == "library") listOf("home", tab) else listOf(tab)

    /** How one PDF's pages are shown: [turns] clockwise quarter turns, and white margins cut when [crop]. */
    data class PdfView(val turns: Int = 0, val crop: Boolean = false)

    /** Where [bookId]'s [PdfView] is kept: each book has its own, since a scan and a textbook need different ones. */
    fun pdfViewKey(bookId: String) = "pdf_view_$bookId"

    fun pdfView(o: Map<String, String>, bookId: String): PdfView {
        val parts = o[pdfViewKey(bookId)]?.split(',').orEmpty()
        return PdfView((parts.getOrNull(0)?.toIntOrNull() ?: 0).mod(4), parts.getOrNull(1) == "1")
    }

    fun encode(view: PdfView) = "${view.turns},${if (view.crop) 1 else 0}"

    val orientations = listOf("auto", "portrait", "landscape")

    fun orientationIndex(o: Map<String, String>) = orientations.indexOf(o[ORIENTATION]).coerceAtLeast(0)

    /** How warm the page is, 0 to 1. Until it is set, the old blue-light choice (0 to 3) says. */
    fun warmth(o: Map<String, String>): Float =
        (o[WARMTH]?.toFloatOrNull() ?: (blueLight(o) * OLD_WARMTH_STEP)).coerceIn(0f, 1f)

    /** The paper's surface, drawn faintly over the page. */
    fun paperTexture(o: Map<String, String>): PaperTexture =
        PaperTexture.entries.firstOrNull { it.name == o[PAPER_TEXTURE] } ?: PaperTexture.NONE

    /** The bookmark hanging over a marked page. */
    fun bookmarkDesign(o: Map<String, String>): BookmarkDesign =
        BookmarkDesign.entries.firstOrNull { it.name == o[BOOKMARK_DESIGN] } ?: BookmarkDesign.RIBBON

    /** What the library's bookcase and shelves are made of. */
    fun shelfMaterial(o: Map<String, String>): ShelfMaterial =
        ShelfMaterial.entries.firstOrNull { it.name == o[SHELF_MATERIAL] } ?: ShelfMaterial.CABINET

    /** The reader's page slider as the edges of the book's pages; otherwise (the usual) one slim line. */
    fun pageEdges(o: Map<String, String>) = o[PAGE_SLIDER] == "edges"

    /** The E-Ink look: black on white in greys only, pages changing at once, whatever paper is chosen. */
    fun eInk(o: Map<String, String>) = on(o, E_INK, false)

    /** 0 is off; 1 to 3 warm the screen more and more. */
    private fun blueLight(o: Map<String, String>) = (o[BLUE_LIGHT]?.toIntOrNull() ?: 0).coerceIn(0, 3)

    /** Taps that turn pages: 0 either half of the page, 1 only the outer edges, 2 none (swipe only). */
    fun tapZone(o: Map<String, String>) = (o[TAP_ZONE]?.toIntOrNull() ?: 0).coerceIn(0, 2)

    /** The volume buttons in the reader: 0 leave them to the phone, 1 volume down turns forward, 2 volume up does. */
    fun volumeKeys(o: Map<String, String>) = (o[VOLUME_KEYS]?.toIntOrNull() ?: 0).coerceIn(0, 2)

    /** Books across the library grid: 0 lets the screen width decide, 2 to 6 fixes it. */
    fun columns(o: Map<String, String>) = (o[COLUMNS]?.toIntOrNull() ?: 0).let { if (it in 2..6) it else 0 }

    val coverRadiusDp = listOf(0, 4, 8, 14, 20)
    val coverSizes = listOf(0.8f, 1f, 1.2f, 1.5f, 1.8f)

    fun glass(o: Map<String, String>): GlassMode =
        runCatching { GlassMode.valueOf(o[GLASS].orEmpty()) }.getOrDefault(GlassMode.FROSTED)

    /** The glass as drawn: the preset's values, with any slider or switch the reader moved taking their place. */
    fun glassLook(raw: Map<String, String>): GlassLook {
        // Fine-tuned values apply only while "Fine-tune the glass" is on; off, the preset alone decides.
        val o = if (raw[GLASS_FINE] == "1") raw else raw - glassCustom.toSet()
        val m = glass(o)
        return GlassLook(
            mode = m,
            blurDp = o[GLASS_BLUR]?.toFloatOrNull() ?: m.blurDp.toFloat(),
            frost = o[GLASS_FROST]?.toFloatOrNull() ?: m.tint,
            themeTint = o[GLASS_TINT]?.toFloatOrNull() ?: 0f,
            saturation = o[GLASS_SATURATION]?.toFloatOrNull() ?: m.saturation,
            refraction = o[GLASS_REFRACTION]?.let { it == "1" } ?: m.refraction,
            outline = o[GLASS_OUTLINE]?.let { it == "1" } ?: true,
            grain = o[GLASS_GRAIN]?.toFloatOrNull() ?: m.grain,
            shine = o[GLASS_SHINE]?.toFloatOrNull() ?: m.shine,
            rim = o[GLASS_RIM]?.toFloatOrNull() ?: m.rim,
            customised = glassCustom.any { it in o }
        )
    }

    /** Material You's scheme style, contrast and custom hue. */
    fun schemeTuning(o: Map<String, String>) = SchemeTuning(
        style = runCatching { SchemeStyle.valueOf(o[SCHEME_STYLE].orEmpty()) }.getOrDefault(SchemeStyle.TONAL_SPOT),
        contrast = (o[CONTRAST]?.toIntOrNull() ?: 0).coerceIn(0, 2),
        customHue = (o[CUSTOM_HUE]?.toFloatOrNull() ?: DEFAULT_HUE).coerceIn(0f, FULL_TURN)
    )

    /** Whether something is on, for switches stored as "1"/"0" with a default. */
    fun on(o: Map<String, String>, key: String, default: Boolean) = o[key]?.let { it == "1" } ?: default

    /** Tab bar labels: 0 icons and labels (default), 1 icons only, 2 a label on the chosen tab only. */
    fun tabLabels(o: Map<String, String>) = (o[TAB_LABELS]?.toIntOrNull() ?: 0).coerceIn(0, 2)

    /** The tab bar's height: 0 compact, 1 standard (default), 2 tall. */
    fun tabHeight(o: Map<String, String>) = (o[TAB_HEIGHT]?.toIntOrNull() ?: 1).coerceIn(0, 2)

    /** Glass in the reader: 0 off (solid bars), 1 blur (the default), 2 liquid (can flicker while pages turn). */
    fun readerGlass(o: Map<String, String>) = (o[READER_GLASS]?.toIntOrNull() ?: 1).coerceIn(0, 2)

    fun coverRadiusIndex(o: Map<String, String>) =
        (o[COVER_RADIUS]?.toIntOrNull() ?: 2).coerceIn(0, coverRadiusDp.lastIndex)

    fun coverSizeIndex(o: Map<String, String>) = sizeIndex(o, COVER_SIZE, 1)

    /** The size kept under [key], as an index into [coverSizes]; [usual] until one is chosen. */
    fun sizeIndex(o: Map<String, String>, key: String, usual: Int) =
        (o[key]?.toIntOrNull() ?: usual).coerceIn(0, coverSizes.lastIndex)

    fun hiddenTools(o: Map<String, String>): Set<String> = hiddenTabs(o + (HIDDEN_TABS to o[HIDDEN_TOOLS].orEmpty()))

    fun hiddenTabs(o: Map<String, String>): Set<String> = names(o, HIDDEN_TABS).toSet()

    /** The names kept under [key], in the order they were written. */
    fun names(o: Map<String, String>, key: String): List<String> =
        o[key]?.split(',')?.filter { it.isNotBlank() }.orEmpty()
}

/** Hands the volume buttons from the activity to the open book while the reader asks for them. */
object ReaderKeys {
    /** Set by the open reader (main thread); null when the buttons belong to the phone. */
    @Volatile
    var onVolume: ((up: Boolean) -> Unit)? = null
}

private const val OLD_WARMTH_STEP = 0.22f
private const val DEFAULT_HUE = 282f
private const val FULL_TURN = 360f
