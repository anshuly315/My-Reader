@file:Suppress("TooManyFunctions") // a function per card and its parts

package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.data.ReadingHistory
import com.flowfolio.core.designsystem.BookCover
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.Scene
import com.flowfolio.core.designsystem.SceneArt
import com.flowfolio.core.designsystem.chromeStart
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.Book
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as DayStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Statistics: time read, the streak, a calendar of reading days and the month's books. Reached from the Notebook. */
@Composable
fun StatsScreen(onBack: () -> Unit, viewModel: ReadingStatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StatsContent(state, onBack)
}

@Composable
internal fun StatsContent(state: ReadingStatsState, onBack: () -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val chrome = LocalChromePadding.current
    val history = state.history
    // Kept as text: a month is not something saved state holds.
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().chromeStart(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = PAGE_WIDTH).fillMaxSize().testTag(LibraryTestTags.STATS_PAGE),
            contentPadding = PaddingValues(
                start = libraryGutter(),
                end = libraryGutter(),
                top = insets.calculateTopPadding(),
                bottom = insets.calculateBottomPadding() + chrome.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PageHeader(R.string.reading_stats_title, R.string.reading_stats_slogan, onBack, Modifier.reveal(0))
            }
            if (history != null) {
                val month = shown?.let(YearMonth::parse) ?: YearMonth.from(history.today)
                if (history.streak > 0) item { StreakArt(history.streak, Modifier.reveal(1)) }
                item { Figures(history, state.finishedThisYear, Modifier.reveal(1)) }
                item { CalendarCard(history, month, state.books, { shown = it.toString() }, Modifier.reveal(2)) }
                item { MonthBooks(history, month, state.books, Modifier.reveal(3)) }
            }
        }
    }
}

/** A garland and lamps over the days read in a row. */
@Composable
private fun StreakArt(streak: Int, modifier: Modifier) =
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SceneArt(Scene.STREAK)
        Text(
            pluralStringResource(R.plurals.home_streak, streak, streak),
            style = FlowFolioType.sectionTitle.copy(color = FlowFolio.palette.ink)
        )
    }

/** A page under a tab: Back, its title and a line under it. */
@Composable
internal fun PageHeader(title: Int, slogan: Int, onBack: () -> Unit, modifier: Modifier = Modifier) = ScreenHeader(
    title = stringResource(title),
    slogan = stringResource(slogan),
    modifier = modifier,
    leading = {
        FlowFolioIconButton(
            onClick = onBack,
            modifier = Modifier.padding(end = 14.dp),
            tooltip = stringResource(R.string.action_back)
        ) { FlowFolioGlyph(Glyph.Back, null, size = 20.dp) }
    }
)

@Composable
private fun Figures(history: ReadingHistory, finished: Int, modifier: Modifier) {
    val today = history.today
    val week = today.with(WeekFields.of(shownLocale()).dayOfWeek(), 1)
    val figures = listOf(
        R.string.reading_stats_today to readTime(history.millisOn(today)),
        R.string.reading_stats_week to readTime(history.millis(week, today)),
        R.string.reading_stats_year to readTime(history.millis(today.withDayOfYear(1), today)),
        R.string.reading_stats_streak to days(history.streak),
        R.string.reading_stats_longest to days(history.longestStreak),
        R.string.reading_stats_finished to "$finished"
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        figures.chunked(FIGURES_PER_ROW).forEach { row ->
            // As tall as the tallest: a label that takes two lines doesn't leave its neighbours shorter.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (label, value) ->
                    Figure(stringResource(label), value, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun days(n: Int) = pluralStringResource(R.plurals.reading_stats_days, n, n)

@Composable
private fun Figure(label: String, value: String, modifier: Modifier) {
    val p = FlowFolio.palette
    Column(
        modifier
            .background(p.surface2, RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(value, style = FlowFolioType.stat.copy(fontSize = 20.sp, color = p.ink), maxLines = 1)
        Text(label, style = FlowFolioType.body.copy(fontSize = 12.sp, color = p.ink2), maxLines = 2)
    }
}

/** The month as a calendar: each day in a deeper shade the more was read on it. A day tapped names its books. */
@Composable
private fun CalendarCard(
    history: ReadingHistory,
    month: YearMonth,
    books: Map<String, Book>,
    onMonth: (YearMonth) -> Unit,
    modifier: Modifier
) {
    val p = FlowFolio.palette
    var picked by remember(month) { mutableStateOf<LocalDate?>(null) }
    FlowFolioCard(modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", shownLocale())),
                    style = FlowFolioType.sectionTitle.merge(FlowFolio.title),
                    modifier = Modifier.weight(1f)
                )
                MonthButton(R.string.reading_stats_previous, month > history.firstMonth, 0f) {
                    onMonth(month.minusMonths(1))
                }
                MonthButton(R.string.reading_stats_next, month < YearMonth.from(history.today), HALF_TURN) {
                    onMonth(month.plusMonths(1))
                }
            }
            val read = history.daysRead(month)
            Text(
                pluralStringResource(R.plurals.reading_stats_days_read, read, read),
                style = FlowFolioType.body.copy(fontSize = 13.sp, color = p.ink2),
                modifier = Modifier.padding(bottom = 12.dp)
            )
            MonthGrid(history, month, picked) { picked = if (picked == it) null else it }
            Legend(Modifier.padding(top = 12.dp))
            picked?.let { DayDetail(it, history, books) }
        }
    }
}

@Composable
private fun MonthButton(label: Int, enabled: Boolean, turn: Float, onClick: () -> Unit) {
    FlowFolioIconButton(
        onClick = { if (enabled) onClick() },
        ghost = true,
        tooltip = stringResource(label)
    ) {
        val p = FlowFolio.palette
        FlowFolioGlyph(
            Glyph.Back,
            null,
            color = if (enabled) p.ink else p.ink3.copy(alpha = DISABLED),
            size = 18.dp,
            modifier = Modifier.rotate(turn)
        )
    }
}

@Composable
private fun MonthGrid(history: ReadingHistory, month: YearMonth, picked: LocalDate?, onPick: (LocalDate) -> Unit) {
    val p = FlowFolio.palette
    val first = WeekFields.of(shownLocale()).firstDayOfWeek
    val lead = Math.floorMod(month.atDay(1).dayOfWeek.value - first.value, DAYS)
    val cells = List(lead) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.clearAndSetSemantics {}) {
            repeat(DAYS) { i ->
                Text(
                    first.plus(i.toLong()).narrow(shownLocale()),
                    style = FlowFolioType.body.copy(fontSize = 12.sp, color = p.ink3),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        cells.chunked(DAYS).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(DAYS) { i ->
                    val day = week.getOrNull(i)
                    if (day == null) {
                        Box(Modifier.weight(1f))
                    } else {
                        DayCell(day, history, day == picked, { onPick(day) }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The phone's language, read so that a page follows a change of it. */
@Composable
@ReadOnlyComposable
internal fun shownLocale(): Locale = LocalConfiguration.current.locales[0]

internal fun DayOfWeek.narrow(locale: Locale): String = getDisplayName(DayStyle.NARROW_STANDALONE, locale)

@Composable
private fun DayCell(day: LocalDate, history: ReadingHistory, picked: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(10.dp)
    val level = levelOf(history.millisOn(day))
    val ahead = day > history.today
    val ring = when {
        picked -> p.ink
        day == history.today -> p.accent
        else -> Color.Transparent
    }
    val said = "${dateText(day)}, ${readTimeOrNone(history.millisOn(day))}"
    Box(
        modifier
            .height(DAY_HEIGHT)
            .clip(shape)
            .background(shade(level), shape)
            .border(2.dp, ring, shape)
            .selectable(picked, enabled = !ahead, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = said },
        contentAlignment = Alignment.Center
    ) {
        Text(
            "${day.dayOfMonth}",
            style = FlowFolioType.body.copy(
                fontSize = 13.sp,
                color = when {
                    ahead -> p.ink3.copy(alpha = DISABLED)
                    level == LEVELS -> p.accentInk
                    else -> p.ink
                }
            )
        )
    }
}

/** How deep a day's shade is: 0 for none, then under 20 minutes, under 45, and more. */
internal fun levelOf(millis: Long): Int = when {
    millis < MINUTE -> 0
    millis < SHORT * MINUTE -> 1
    millis < LONG * MINUTE -> 2
    else -> LEVELS
}

/** One hue from the surface to the accent, so more reading only ever looks deeper. */
@Composable
private fun shade(level: Int): Color {
    val p = FlowFolio.palette
    return lerp(p.surface2, p.accent, SHADES[level])
}

@Composable
private fun Legend(modifier: Modifier) {
    val p = FlowFolio.palette
    val style = FlowFolioType.body.copy(fontSize = 12.sp, color = p.ink3)
    Row(
        modifier.clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(stringResource(R.string.reading_stats_less), style = style)
        SHADES.indices.forEach { Box(Modifier.size(14.dp).background(shade(it), RoundedCornerShape(4.dp))) }
        Text(stringResource(R.string.reading_stats_more), style = style)
    }
}

@Composable
private fun DayDetail(day: LocalDate, history: ReadingHistory, books: Map<String, Book>) {
    val p = FlowFolio.palette
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "${dateText(day)} · ${readTimeOrNone(history.millisOn(day))}",
            style = FlowFolioType.rowLabel.copy(color = p.ink)
        )
        history.books(day, day).forEach { (id, millis) ->
            val title = books[id]?.title ?: return@forEach
            Text(
                "$title · ${readTime(millis)}",
                style = FlowFolioType.body.copy(fontSize = 13.sp, color = p.ink2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun readTimeOrNone(millis: Long) =
    if (millis <= 0L) stringResource(R.string.reading_stats_none) else readTime(millis)

@Composable
private fun dateText(day: LocalDate): String =
    day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(shownLocale()))

/** The month's books, the most read first, each with a bar against the first. */
@Composable
private fun MonthBooks(history: ReadingHistory, month: YearMonth, books: Map<String, Book>, modifier: Modifier) {
    val p = FlowFolio.palette
    val rows = history.books(month).mapNotNull { (id, ms) -> books[id]?.let { it to ms } }.take(MONTH_BOOKS)
    val most = rows.firstOrNull()?.second ?: return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.reading_stats_month_books),
            style = FlowFolioType.sectionTitle.merge(FlowFolio.title),
            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
        )
        rows.forEach { (book, millis) ->
            val cover by rememberCover(book)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BookCover(book.face(cover), Modifier.width(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        book.title,
                        style = FlowFolioType.rowLabel.copy(color = p.ink),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth((millis.toFloat() / most).coerceIn(MIN_BAR, 1f))
                            .height(6.dp)
                            .background(p.accent, RoundedCornerShape(3.dp))
                    )
                }
                Text(readTime(millis), style = FlowFolioType.body.copy(fontSize = 13.sp, color = p.ink2))
            }
        }
    }
}

private const val DAYS = 7
private const val FIGURES_PER_ROW = 3
private const val MONTH_BOOKS = 6
private const val HALF_TURN = 180f
private const val DISABLED = 0.5f
private const val MIN_BAR = 0.02f
private const val MINUTE = 60_000L
private const val SHORT = 20
private const val LONG = 45

/** The deepest shade's level: its day number is written in the accent's own ink. */
private const val LEVELS = 3
private val SHADES = floatArrayOf(0f, 0.2f, 0.42f, 1f)
private val DAY_HEIGHT = 40.dp
private val PAGE_WIDTH = 720.dp
