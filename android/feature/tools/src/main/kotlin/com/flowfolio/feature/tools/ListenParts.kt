@file:Suppress("TooManyFunctions") // the small parts of one page

package com.flowfolio.feature.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowfolio.core.catalog.AudioBook
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioChip
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioSlider
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.pressFeel

/** One audiobook: its cover, listening to it, the player while it plays, what it is about and its chapters. */
@Composable
internal fun AudioPage(listed: CatalogBook, shown: ListenShown, actions: ListenActions, padding: PaddingValues) {
    val p = FlowFolio.palette
    val full = shown.state.full[listed.key]
    val book = full?.book ?: listed
    val now = shown.playing?.takeIf { it.key == listed.key }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = GUTTER,
            end = GUTTER,
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(CHAPTER_GAP)
    ) {
        item(key = "back") { ToolsHeader("", "", stringResource(R.string.tools_back), actions.onBack) }
        item(key = "book") { Part { AudioHead(book, full) } }
        item(key = "play") {
            Part {
                when {
                    now != null -> Player(now, actions.model.player)
                    full != null -> Start(full, shown.recent.firstOrNull { it.book.book.key == listed.key }, actions)
                    listed.key in shown.state.failed -> Trouble(R.string.listen_failed) { actions.onBook(listed) }
                    else -> Waiting()
                }
            }
        }
        if (book.summary.isNotEmpty()) item(key = "about") { Part { About(book.summary) } }
        if (full != null) {
            item(key = "chapters") {
                Part {
                    Text(
                        stringResource(R.string.listen_chapters),
                        style = FlowFolioType.sectionTitle.merge(FlowFolio.title)
                    )
                }
            }
            itemsIndexed(full.tracks, key = { i, _ -> "chapter $i" }) { i, track ->
                Chapter(i + 1, track.title, track.seconds, now?.index == i) { actions.model.play(full, i) }
            }
        }
        shown.recent.firstOrNull { it.book.book.key == listed.key }?.let { heard ->
            item(key = "forget") {
                Part { Forget { actions.model.forget(heard) } }
            }
        }
        item(key = "rights") {
            Part {
                Text(stringResource(R.string.listen_rights), style = FlowFolioType.rowDetail.copy(color = p.ink3))
            }
        }
    }
}

/** A part of the page, set further from what is above it than one chapter is from the next. */
@Composable
private fun Part(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().padding(top = 10.dp)) { content() }

@Composable
private fun Forget(onClick: () -> Unit) =
    FlowFolioButton(stringResource(R.string.listen_forget), onClick, style = ButtonStyle.GHOST, small = true)

@Composable
private fun AudioHead(book: CatalogBook, full: AudioBook?) {
    val p = FlowFolio.palette
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RemoteCover(
            book.coverUrl,
            Modifier.width(BIG_COVER).shadow(14.dp, RoundedCornerShape(COVER_CORNER)).squareShape(),
            book.title
        )
        Text(
            book.title,
            style = FlowFolioType.screenTitle.merge(FlowFolio.title),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp)
        )
        Text(
            book.authors.joinToString(", ").ifEmpty { stringResource(R.string.discover_unknown_author) },
            style = FlowFolioType.body.copy(color = p.ink2),
            textAlign = TextAlign.Center
        )
        if (full != null) {
            val chapters = pluralStringResource(R.plurals.listen_chapter_count, full.tracks.size, full.tracks.size)
            Text(
                listOfNotNull(chapters, full.seconds.takeIf { it > 0 }?.let { length(it) }).joinToString("  ·  "),
                style = FlowFolioType.rowDetail.copy(color = p.ink3),
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Before the book plays: one button, which carries on from where it was left when it was begun before. */
@Composable
private fun Start(book: AudioBook, left: Heard?, actions: ListenActions) {
    val begun = left != null && (left.index > 0 || left.position > 0)
    FlowFolioButton(
        if (begun) {
            stringResource(R.string.listen_resume, book.tracks[left!!.index].title)
        } else {
            stringResource(R.string.listen_listen)
        },
        { actions.model.play(book) },
        Modifier.fillMaxWidth(),
        icon = Glyph.Play
    )
}

@Composable
private fun Waiting() = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically
) {
    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = FlowFolio.palette.ink2)
    Text(stringResource(R.string.listen_getting), style = FlowFolioType.body.copy(color = FlowFolio.palette.ink2))
}

@Composable
private fun Trouble(text: Int, onRetry: () -> Unit) = Column(
    Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp)
) {
    Text(
        stringResource(text),
        style = FlowFolioType.body.copy(color = FlowFolio.palette.ink2),
        textAlign = TextAlign.Center
    )
    FlowFolioButton(stringResource(R.string.explore_retry), onRetry, style = ButtonStyle.SOFT)
}

/** The whole player: the chapter, the place in it, the controls, the speed and the sleep timer. */
@Composable
private fun Player(now: Listening, model: ListenPlayer) {
    val p = FlowFolio.palette
    FlowFolioCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                now.track.title,
                style = FlowFolioType.rowLabel.copy(color = p.ink),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (now.failed) {
                Trouble(R.string.listen_trouble, model::toggle)
                return@Column
            }
            val length = now.duration.takeIf { it > 0 } ?: (now.track.seconds * MILLIS)
            FlowFolioSlider(
                if (length > 0) (now.position / length.toFloat()).coerceIn(0f, 1f) else 0f,
                { model.seekTo((it * length).toInt()) },
                stringResource(R.string.listen_place),
                Modifier.fillMaxWidth(),
                enabled = length > 0,
                readout = { clock((it * length).toInt() / MILLIS) + " / " + clock(length / MILLIS) }
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Jump("−15", stringResource(R.string.listen_back)) { model.skip(-ListenService.BACK_MS) }
                FlowFolioIconButton(model::previous, tooltip = stringResource(R.string.listen_previous)) {
                    FlowFolioGlyph(Glyph.SkipPrevious, null, color = p.ink)
                }
                PlayButton(now, model::toggle, 60.dp)
                FlowFolioIconButton(model::next, tooltip = stringResource(R.string.listen_next)) {
                    FlowFolioGlyph(Glyph.SkipNext, null, color = p.ink)
                }
                Jump("+30", stringResource(R.string.listen_on)) { model.skip(ListenService.ON_MS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FlowFolioChip(stringResource(R.string.listen_speed, speed(now.rate)), now.rate != 1f, model::cycleSpeed)
                val left = now.sleepAt?.let { ((it - System.currentTimeMillis()) / MINUTE_MS).toInt() + 1 }
                FlowFolioChip(
                    if (left == null) {
                        stringResource(R.string.listen_sleep)
                    } else {
                        pluralStringResource(R.plurals.listen_sleep_in, left, left)
                    },
                    left != null,
                    { model.sleepIn(SLEEPS.firstOrNull { it > (left ?: 0) }) },
                    glyph = Glyph.Clock
                )
            }
        }
    }
}

/** Play or pause in the accent, turning while the sound is on its way. */
@Composable
internal fun PlayButton(now: Listening, onClick: () -> Unit, size: Dp) {
    val p = FlowFolio.palette
    val label = stringResource(if (now.playing) R.string.listen_pause else R.string.listen_play)
    Box(
        Modifier
            .pressFeel()
            .size(size)
            .clip(CircleShape)
            .background(p.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        if (now.waiting && !now.failed) {
            CircularProgressIndicator(Modifier.size(size / 2.5f), strokeWidth = 2.dp, color = p.accentInk)
        } else {
            FlowFolioGlyph(
                if (now.playing) Glyph.Pause else Glyph.Play,
                null,
                color = p.accentInk,
                size = size / 2.2f,
                glow = false
            )
        }
    }
}

@Composable
private fun Jump(text: String, label: String, onClick: () -> Unit) =
    FlowFolioIconButton(onClick, tooltip = label, ghost = true) {
        Text(text, style = FlowFolioType.pill.copy(color = FlowFolio.palette.ink2))
    }

/** What the book is about: a few lines, and the rest at a tap. */
@Composable
private fun About(summary: String) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable { all = !all },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.listen_about), style = FlowFolioType.sectionTitle.merge(FlowFolio.title))
        Text(
            summary,
            style = FlowFolioType.body.copy(color = FlowFolio.palette.ink2),
            maxLines = if (all) Int.MAX_VALUE else SHORT,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Chapter(number: Int, title: String, seconds: Int, current: Boolean, onPlay: () -> Unit) {
    val p = FlowFolio.palette
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (current) p.accentSoft else p.surface)
            .clickable(role = Role.Button, onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.widthIn(min = 22.dp), contentAlignment = Alignment.Center) {
            if (current) {
                FlowFolioGlyph(Glyph.Bars, null, color = p.accent, size = 18.dp)
            } else {
                Text("$number", style = FlowFolioType.rowDetail.copy(color = p.ink3))
            }
        }
        Text(
            title,
            style = FlowFolioType.rowLabel.copy(color = if (current) p.accent else p.ink),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (seconds > 0) Text(clock(seconds), style = FlowFolioType.rowDetail.copy(color = p.ink3))
    }
}

internal fun Modifier.squareShape(): Modifier =
    this.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(COVER_CORNER))

/** A time as a player shows it: 4:07, or 1:04:07. */
internal fun clock(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val hours = s / HOUR
    val minutes = s % HOUR / MINUTE
    val rest = "%02d".format(s % MINUTE)
    return if (hours > 0) "$hours:${"%02d".format(minutes)}:$rest" else "$minutes:$rest"
}

/** A length in words: 42 min, or 10 h 18 min. */
internal fun length(seconds: Int): String {
    val minutes = (seconds + MINUTE / 2) / MINUTE
    return if (minutes >= MINUTE) "${minutes / MINUTE} h ${minutes % MINUTE} min" else "$minutes min"
}

internal fun speed(rate: Float): String = (if (rate % 1f == 0f) "%.0f" else "%.2f").format(rate).trimEnd('0') + "×"

private const val MILLIS = 1000
private const val MINUTE = 60
private const val HOUR = 3600
private const val MINUTE_MS = 60_000L
private const val SHORT = 5
private val CHAPTER_GAP = 8.dp
private val SLEEPS = listOf(15, 30, 45, 60)
