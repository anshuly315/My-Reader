package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioSegmented
import com.flowfolio.core.designsystem.FlowFolioStepper
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.LocalCoverScale
import com.flowfolio.core.designsystem.LocalLibraryColumns
import com.flowfolio.core.designsystem.LocalShelfSpines
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options

/** How the bookcase's books stand: their covers facing out, or on their side with their spines showing. */
@Composable
internal fun BooksStand(onOption: (String, String) -> Unit) = Column(Modifier.padding(top = 18.dp)) {
    Text(
        stringResource(R.string.books_stand).uppercase(),
        style = FlowFolioType.eyebrow.copy(color = FlowFolio.palette.ink3),
        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
    )
    FlowFolioSegmented(
        listOf(stringResource(R.string.books_facing), stringResource(R.string.books_spines)),
        if (LocalShelfSpines.current) 1 else 0,
        { onOption(Options.SHELF_SPINES, it.toString()) },
        Modifier.testTag(LibraryTestTags.BOOKS_STAND)
    )
}

/** The size of the library's covers in [view], stepped as a pinch steps it, for whoever would rather press a button. */
@Composable
internal fun CoverSize(view: LibraryView, onOption: (String, String) -> Unit) {
    val columns = LocalLibraryColumns.current
    val scale = LocalCoverScale.current
    val across = rowsFor(view, booksPerRow())
    val index = Options.coverSizes.indexOf(scale).coerceAtLeast(0)
    fun next(direction: Int) = pinchTo(
        view,
        index,
        columns,
        direction,
        across = { across(Options.coverSizes[it]) },
        lists = emptyList()
    ) as? PinchResult.Option
    val value = if (LocalShelfSpines.current && view == LibraryView.BOOKCASE) {
        // As many spines stand on a shelf as fit, so there is no number of them to give.
        val (step, of) = sizeStep(Options.coverSizes.map(across), index, columns)
        stringResource(R.string.view_step, step, of)
    } else {
        inARow((if (columns > 0) columns else across(scale)) + if (view == LibraryView.COVERS) 2 else 0)
    }
    SizeRow(value, next(-1)?.let { { onOption(it.key, it.value) } }, next(1)?.let { { onOption(it.key, it.value) } })
}

@Composable
private fun inARow(per: Int) = pluralStringResource(R.plurals.view_across, per, per)

/** Which size this is, and of how many that differ: [looks] is how many stand in a row at each cover size. */
internal fun sizeStep(looks: List<Int>, index: Int, columns: Int): Pair<Int, Int> = if (columns > 0) {
    MAX_COLUMNS - columns + 1 to MAX_COLUMNS - MIN_COLUMNS + 1
} else {
    looks.distinct().indexOf(looks[index]) + 1 to looks.distinct().size
}

/** The same for a page with a [size] of its own, in its menu. */
@Composable
internal fun PageSizeRow(size: PageSize, modifier: Modifier = Modifier) = SizeRow(
    inARow(size.per),
    size.next(-1)?.let { { size.onSize(it) } },
    size.next(1)?.let { { size.onSize(it) } },
    modifier,
    FlowFolioType.body.copy(fontSize = 15.sp),
    // Close together: any wider than its other entries, and a menu no longer fits beside its button.
    gap = 2.dp
)

/** The size now ([value]), with a button for a smaller one and a button for a bigger one; null at an end. */
@Composable
private fun SizeRow(
    value: String,
    smaller: (() -> Unit)?,
    bigger: (() -> Unit)?,
    modifier: Modifier = Modifier.padding(start = 6.dp, top = 14.dp),
    style: TextStyle = FlowFolioType.rowLabel,
    gap: Dp = 12.dp
) = Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    val label = stringResource(R.string.view_size)
    Text(
        label,
        style = style.copy(color = FlowFolio.palette.ink),
        modifier = Modifier.weight(1f).padding(end = 8.dp)
    )
    FlowFolioStepper(
        value = value,
        onDecrease = { smaller?.invoke() },
        onIncrease = { bigger?.invoke() },
        label = label,
        modifier = Modifier.testTag(LibraryTestTags.VIEW_SIZE),
        canDecrease = smaller != null,
        canIncrease = bigger != null,
        gap = gap
    )
}

/** A size row's place in a menu, in line with the menu's own entries. */
internal val MENU_ROW = Modifier.padding(start = 12.dp, end = 4.dp)
