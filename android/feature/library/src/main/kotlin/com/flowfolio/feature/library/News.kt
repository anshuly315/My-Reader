package com.flowfolio.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.DialogAction
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioDialog
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.Picture
import com.flowfolio.core.designsystem.SoftTile
import com.flowfolio.core.designsystem.scrollFootFade
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One line of the notes as the reader sees it: a few words for a title when it has them, and what they mean. */
internal data class News(val title: String?, val text: String, val fixed: Boolean = false)

/**
 * "**A title.** What it means." in its two parts. A line whose bold words run on into the sentence stays whole, and
 * one that starts with "Fixed" is a repair, told without that word: they stand together under it.
 */
internal fun news(line: NotesLine): News {
    val plain = line.text.replace("**", "")
    val parts = TITLED.matchEntire(line.text)?.destructured
    return when {
        plain.startsWith(FIXED) -> {
            val what = plain.removePrefix(FIXED).trimStart(':', '.', ' ').replaceFirstChar(Char::uppercase)
            News(null, what, fixed = true)
        }

        parts == null -> News(null, line.text)

        else -> News(parts.component1().removeSuffix("."), parts.component2())
    }
}

/**
 * What a version brings, in a window: once after an update, and from Settings before one. Only its button closes it.
 */
@Composable
fun NewsDialog(title: String, notes: VersionNotes?, close: String, onClose: () -> Unit) = FlowFolioDialog(
    onDismissRequest = {},
    title = title,
    body = stringResource(R.string.news_intro),
    picture = Picture.PARCEL,
    wide = true,
    actions = listOf(DialogAction(close, ButtonStyle.PRIMARY, onClick = onClose))
) {
    val scroll = rememberScrollState()
    Column(
        Modifier.padding(top = 14.dp).heightIn(max = 400.dp).scrollFootFade(scroll).verticalScroll(scroll)
    ) { notes?.let { NewsList(it) } }
}

/** A version's news, each with an icon for what it is about, and then its repairs. */
@Composable
internal fun NewsList(notes: VersionNotes) {
    val p = FlowFolio.palette
    val all = remember(notes) { notes.sections.flatMap { it.lines }.map(::news) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        all.filterNot { it.fixed }.forEach { news ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftTile(news.glyph, size = 34.dp)
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    news.title?.let { Text(it, style = FlowFolioType.rowLabel.copy(color = p.ink)) }
                    Text(bold(news.text), style = FlowFolioType.sub.copy(lineHeight = LINE, color = p.ink2))
                }
            }
        }
        val fixed = all.filter { it.fixed }
        if (fixed.isNotEmpty()) {
            Text(
                stringResource(R.string.news_fixed).uppercase(),
                style = FlowFolioType.eyebrow.copy(color = p.accent),
                modifier = Modifier.padding(top = 4.dp).semantics { heading() }
            )
        }
        fixed.forEach { news ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowFolioGlyph(
                    Glyph.Check,
                    null,
                    Modifier.padding(top = 2.dp),
                    color = p.ok,
                    size = 16.dp,
                    glow = false
                )
                Text(news.text, style = FlowFolioType.sub.copy(lineHeight = LINE, color = p.ink2))
            }
        }
    }
}

/** Every version of Pagewell: [first] open, the earlier ones a tap away. */
@Composable
fun ChangelogView(all: List<VersionNotes>, first: VersionNotes?) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        first?.let {
            Text(it.named(), style = FlowFolioType.sub.copy(color = FlowFolio.palette.ink3))
            NewsList(it)
        }
        all.filter { it.version != first?.version }.forEach { EarlierVersion(it) }
    }
}

@Composable
private fun EarlierVersion(notes: VersionNotes) {
    val p = FlowFolio.palette
    var open by rememberSaveable(notes.version) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) UP else DOWN, tween(Motion.MEDIUM_MS), label = "earlier")
    val action = stringResource(if (open) R.string.changelog_hide else R.string.changelog_show)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = action) { open = !open }
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(notes.named(), style = FlowFolioType.rowLabel.copy(color = p.ink), modifier = Modifier.weight(1f))
            FlowFolioGlyph(Glyph.Back, null, Modifier.rotate(turn), color = p.ink3, size = 18.dp, glow = false)
        }
        AnimatedVisibility(open) { NewsList(remember(notes) { Changelog.forReaders(notes) }) }
    }
}

/** "Pagewell 1.0 · 25 December 2026"; what came before the first version of its own has no number to show. */
@Composable
private fun VersionNotes.named(): String {
    val locale = shownLocale()
    val day = remember(date, locale) {
        runCatching { LocalDate.parse(date) }.getOrNull()
            ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
    }
    val name = if (version.startsWith("0.")) {
        stringResource(R.string.changelog_before)
    } else {
        stringResource(R.string.settings_version_line, version)
    }
    return listOfNotNull(name, day).joinToString(" · ")
}

/** The icon for a piece of news, by the first of these words in its title. */
internal val News.glyph: Glyph
    get() {
        val words = (title ?: text).lowercase()
        return ICONS.firstOrNull { (word, _) -> word in words }?.second ?: Glyph.Sparkle
    }

private val ICONS = listOf(
    "cabinet" to Glyph.Bookcase,
    "their side" to Glyph.Library,
    "size" to Glyph.Grid,
    "arrange" to Glyph.Sliders,
    "home" to Glyph.Home,
    "author" to Glyph.Glasses,
    "explore" to Glyph.Compass,
    "recommended" to Glyph.Compass,
    "shel" to Glyph.Shelves,
    "bookcase" to Glyph.Bookcase,
    "pdf" to Glyph.Tools,
    "question" to Glyph.Help,
    "sound" to Glyph.Sound,
    "listen" to Glyph.Sound,
    "bookmark" to Glyph.Bookmark,
    "slider" to Glyph.Riffle,
    "read" to Glyph.OpenBook,
    "book" to Glyph.Book,
    "colour" to Glyph.Picture,
    "text" to Glyph.TextSize
)

private fun bold(text: String) = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part) } else append(part)
    }
}

private const val FIXED = "Fixed"
private val TITLED = Regex("""\*\*([^*]+[.?!])\*\*\s*(.+)""")
private val LINE = 19.5.sp

/** The back chevron pointing down for a closed version, and up for an open one. */
private const val DOWN = -90f
private const val UP = -270f
