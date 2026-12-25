package com.flowfolio.feature.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.flowfolio.core.designsystem.BookSpine
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.LocalShelfSpines
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.SpineCloth
import com.flowfolio.core.designsystem.reducedMotion
import com.flowfolio.core.designsystem.rememberShelfLook
import com.flowfolio.core.designsystem.standsOnShelf
import com.flowfolio.core.model.Availability
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.shortTitle
import kotlin.math.ln

/** A book on a shelf with its spine out, [width] thick; or with its cover out ([faces]), the one being read. */
internal class Spine(val item: LibraryItem, val width: Dp, val height: Dp, val faces: Boolean = false) {
    /** What it takes of the shelf: a cover's pages stand out at its side, and it keeps clear of the next book. */
    val room: Dp get() = if (faces) width + BESIDE_COVER else width
}

/** The bookcase with its books on their side: what stands on each shelf, and what moves them when the size changes. */
internal class SpineShelves(val rows: List<List<Spine>>, val tall: Dp, val morph: PlaceMorph)

/**
 * Fills shelves [room] wide with [items], one after another: a longer book is thicker, and no two are quite the same
 * height. The tallest is [tall]. The book [facing] shows its cover.
 */
internal fun spineRows(items: List<LibraryItem>, room: Dp, tall: Dp, facing: String?): List<List<Spine>> {
    val rows = mutableListOf<MutableList<Spine>>()
    var left = 0.dp
    items.forEach { item ->
        val spine = item.standing(tall, item.book.id == facing)
        if (rows.isEmpty() || spine.room > left) {
            rows += mutableListOf<Spine>()
            left = room
        }
        rows.last().add(spine)
        left -= spine.room + BETWEEN
    }
    return rows
}

private fun LibraryItem.standing(tall: Dp, faces: Boolean): Spine {
    if (faces) return Spine(this, tall * COVER_SHAPE, tall, true)
    val own = (book.id.hashCode() and Int.MAX_VALUE) % OWN / OWN.toFloat()
    val thick = tall * (THIN + THICKER * thickness(book.pageCount, own))
    return Spine(this, thick.coerceAtLeast(LEAST), tall * (1f - SHORTER * own))
}

/** 0 for a leaflet to 1 for a very long book; [unknown] for one whose pages have not been counted. */
internal fun thickness(pages: Int, unknown: Float): Float =
    if (pages <= 0) unknown else (ln(pages / LEAFLET) / ln(TOME / LEAFLET)).coerceIn(0f, 1f)

/** The bookcase's books on their side, when the reader has them so; null while they face out, or in another view. */
@Composable
internal fun rememberSpines(state: LibraryUiState, perRow: Int, list: LazyListState): SpineShelves? {
    val on = LocalShelfSpines.current && state.view == LibraryView.BOOKCASE
    val page = LocalWindowInfo.current.containerDpSize.width -
        LocalChromePadding.current.calculateStartPadding(LocalLayoutDirection.current)
    val room = page - rememberShelfLook().side * 2
    // As tall as the covers would be at this size, so that a step of a pinch does the same to either.
    val tall = ((room - rowGap(perRow) * (perRow - 1)) / perRow / COVER_SHAPE).coerceIn(LOWEST, TALLEST)
    val reading = state.continueReading?.book?.id
    val rows = remember(on, state.items, room, tall, reading) {
        if (on) spineRows(state.items, room, tall, reading) else emptyList()
    }
    val morph = remember { PlaceMorph() }
    MoveSpines(morph, list, rows, tall)
    return if (on) SpineShelves(rows, tall, morph) else null
}

/** Moves the spines when their size ([tall]) changes; the shelf at the top of the page keeps its first book there. */
@Composable
private fun MoveSpines(morph: PlaceMorph, list: LazyListState, rows: List<List<Spine>>, tall: Dp) {
    val still = reducedMotion
    val shown = remember { arrayOf<Pair<Dp, List<List<Spine>>>?>(null) }
    var steps by remember { mutableIntStateOf(0) }
    SideEffect {
        val (size, before) = shown[0] ?: (tall to rows)
        shown[0] = tall to rows
        if (size == tall || before.isEmpty() || rows.isEmpty()) return@SideEffect
        list.keepTop(before, rows)
        if (!still) {
            morph.step()
            steps++
        }
    }
    LaunchedEffect(steps) { morph.settle() }
}

private fun LazyListState.keepTop(before: List<List<Spine>>, now: List<List<Spine>>) {
    val key = layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String ?: return
    val row = key.takeIf { it.startsWith(SPINE_ROW) }?.removePrefix(SPINE_ROW)?.toIntOrNull()
    val first = row?.let(before::getOrNull)?.firstOrNull()?.item?.book?.id
    val next = now.indexOfFirst { shelf -> shelf.any { it.item.book.id == first } }
    if (row != null && next >= 0) requestScrollToItem(firstVisibleItemIndex - row + next, firstVisibleItemScrollOffset)
}

/**
 * A movement for things that a new layout puts anywhere at all: each is laid out where it belongs at once, and drawn
 * from where it was on the screen, at the size it was. A step that comes while the last still settles carries on from
 * what is shown.
 */
@Stable
internal class PlaceMorph {
    private val places = HashMap<String, LayoutCoordinates>()
    private var was: Map<String, Rect> = emptyMap()
    private var t by mutableFloatStateOf(1f)

    fun placed(name: String, at: LayoutCoordinates) {
        places[name] = at
    }

    /** To be called before the new layout is made. */
    fun step() {
        places.values.removeAll { !it.isAttached }
        was = places.mapValues { (name, at) -> shown(name, at.bounds()) }
        t = 0f
    }

    suspend fun settle() {
        if (t < 1f) animate(t, 1f, animationSpec = morphSpec()) { value, _ -> t = value }
    }

    private fun shown(name: String, at: Rect): Rect = was[name]?.takeIf { t < 1f }?.let { lerp(it, at, t) } ?: at

    fun draw(name: String, layer: GraphicsLayerScope) {
        if (t >= 1f) return
        val at = places[name]?.takeIf { it.isAttached }?.bounds() ?: return
        val from = was[name]
        // What was not on the screen before comes in where it stands.
        if (from == null) layer.alpha = t
        val now = from?.let { lerp(it, at, t) } ?: at
        layer.transformOrigin = TransformOrigin(0f, 0f)
        layer.scaleX = now.width / at.width.coerceAtLeast(1f)
        layer.scaleY = now.height / at.height.coerceAtLeast(1f)
        layer.translationX = now.left - at.left
        layer.translationY = now.top - at.top
    }

    private fun LayoutCoordinates.bounds() = Rect(positionInRoot(), size.toSize())
}

private fun Modifier.movedBy(morph: PlaceMorph, name: String): Modifier =
    onPlaced { morph.placed(name, it) }.graphicsLayer { morph.draw(name, this) }

/** One book of a shelf of [spines]: it opens, offers its menu and is ticked as a cover is. */
@Composable
internal fun ShelvedBook(spine: Spine, actions: LibraryActions, morph: PlaceMorph) {
    val place = Modifier.movedBy(morph, spine.item.book.id)
    if (spine.faces) {
        val cover = Modifier.padding(end = BESIDE_COVER).then(place).width(spine.width)
        StandingBook(spine.item, GRID_ORIGIN, actions, cover, coverLook = Modifier.standsOnShelf()) {}
    } else {
        StandingSpine(spine, actions, place)
    }
}

/** A spine on the shelf. Under a finger it comes up a little, as a book does when it is drawn out. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandingSpine(spine: Spine, actions: LibraryActions, modifier: Modifier) {
    val item = spine.item
    val book = item.book
    val cover by rememberCover(book)
    val cloth = remember(book.id, cover?.colors) { SpineCloth.of(cover?.colors, book.id) }
    val color by animateColorAsState(cloth.color, label = "cloth")
    var menu by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val drawn by animateFloatAsState(if (pressed) DRAWN_OUT else 0f, Motion.springSpec(), label = "drawn")
    val selection = actions.selection
    Box(
        modifier
            .size(spine.width, spine.height)
            .graphicsLayer {
                translationY = -drawn * size.height
                alpha = if (item.availability == Availability.MISSING) MISSING_FADE else 1f
            }
            .standsOnShelf()
            .semantics { contentDescription = book.title }
            .testTag(LibraryTestTags.book(book.id))
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = { selection.tickOr(book.id) { actions.onOpen(item, GRID_ORIGIN) } },
                onLongClick = { selection.tickOr(book.id) { menu = true } }
            )
    ) {
        BookSpine(shortTitle(book.title), book.spineAuthor(), cloth.copy(color = color), Modifier.fillMaxSize())
        selection?.let { SelectionMark(it, book.id) }
        BookMenu(item, GRID_ORIGIN, menu, actions) { menu = false }
    }
}

/** The author as a spine names one: by the family name, "Austen" for both "Jane Austen" and "Austen, Jane". */
internal fun Book.spineAuthor(): String? {
    val name = author?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (',' in name) name.substringBefore(',').trim() else name.substringAfterLast(' ')
}

/** The keys of the shelves of spines, before each one's number. */
internal const val SPINE_ROW = "spines-"
internal val BETWEEN = 1.dp
private val BESIDE_COVER = 7.dp

/** The thinnest a spine may be and still be tapped. */
private val LEAST = 24.dp
private val LOWEST = 96.dp
private val TALLEST = 280.dp
private const val THIN = 0.13f
private const val THICKER = 0.15f
private const val SHORTER = 0.13f
private const val OWN = 101
private const val LEAFLET = 24f
private const val TOME = 1400f
private const val DRAWN_OUT = 0.05f
private const val MISSING_FADE = 0.5f
